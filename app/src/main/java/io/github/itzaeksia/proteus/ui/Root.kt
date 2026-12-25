package io.github.itzaeksia.proteus.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.itzaeksia.proteus.MainViewModel
import io.github.itzaeksia.proteus.Stage
import io.github.itzaeksia.proteus.data.Settings
import io.github.itzaeksia.proteus.theme.LocalShades

private enum class Page { SHRINK, SETTINGS, LOOK }

@Composable
fun ProteusRoot(model: MainViewModel, settings: Settings) {
    val context = LocalContext.current
    var page by rememberSaveable { mutableStateOf(Page.SHRINK) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) model.choose(it) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { if (it != null) model.saveTo(it) }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }

    BackHandler(page != Page.SHRINK) { page = if (page == Page.LOOK) Page.SETTINGS else Page.SHRINK }
    // While it's working, that screen asks before stopping.
    BackHandler(page == Page.SHRINK && model.stage != Stage.Start && model.stage !is Stage.Working) { model.restart() }

    Box(Modifier.fillMaxSize().background(LocalShades.current.bg).displayCutoutPadding()) {
        // Progress changes the stage many times a second, so only a new kind of stage counts as a new screen.
        AnimatedContent(
            targetState = page to model.stage,
            contentKey = { (shown, stage) -> if (shown == Page.SHRINK) stage::class else shown },
            transitionSpec = { (fadeIn(tween(220, 60)) + slideInVertically(tween(260)) { it / 24 }) togetherWith fadeOut(tween(90)) },
            label = "screen",
        ) { (shown, stage) ->
            when (shown) {
                Page.SETTINGS -> SettingsScreen(settings, onBack = { page = Page.SHRINK }, onLook = { page = Page.LOOK }, onLink = { context.open(it) })
                Page.LOOK -> LookScreen(settings, model::changeSettings) { page = Page.SETTINGS }
                Page.SHRINK -> when (stage) {
                    Stage.Start -> StartScreen(onPick = pick, onSettings = { page = Page.SETTINGS })
                    Stage.Reading -> ReadingScreen()
                    is Stage.Ready -> ReadyScreen(stage.chosen, onBack = model::restart) { model.shrink(stage.chosen, it) }
                    is Stage.Working -> WorkingScreen(stage, model::stop)
                    is Stage.Done -> DoneScreen(
                        stage,
                        onSave = { saver.launch("${stage.name}.mp4") },
                        onWatch = { stage.saved?.let { context.watch(it) } },
                        onShare = { stage.saved?.let { context.share(it) } },
                        onAnother = model::restart,
                    )
                    is Stage.Failed -> FailedScreen(stage.why, again = stage.chosen != null, onAgain = { stage.chosen?.let(model::pickAgain) }, onAnother = model::restart)
                }
            }
        }
    }
}

private fun Context.open(link: String) = go(Intent(Intent.ACTION_VIEW, Uri.parse(link)), "No browser found")

private fun Context.watch(video: Uri) =
    go(Intent(Intent.ACTION_VIEW).setDataAndType(video, "video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "No app found to play it")

private fun Context.share(video: Uri) {
    val send = Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, video).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The chooser passes the permission on only if the video is here as well.
    send.clipData = ClipData.newRawUri(null, video)
    go(Intent.createChooser(send, null), "No app found to share with")
}

private fun Context.go(intent: Intent, otherwise: String) {
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(this, otherwise, Toast.LENGTH_LONG).show()
    }
}
