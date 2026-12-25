package io.github.itzaeksia.proteus

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.itzaeksia.proteus.data.Settings
import io.github.itzaeksia.proteus.data.SettingsStore
import io.github.itzaeksia.proteus.model.Plan
import io.github.itzaeksia.proteus.model.sizeText
import io.github.itzaeksia.proteus.video.Chosen
import io.github.itzaeksia.proteus.video.Problem
import io.github.itzaeksia.proteus.video.Shrinker
import io.github.itzaeksia.proteus.video.canSaveToGallery
import io.github.itzaeksia.proteus.video.copyTo
import io.github.itzaeksia.proteus.video.readVideo
import io.github.itzaeksia.proteus.video.saveToGallery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Where someone is with the one video they're shrinking. */
sealed interface Stage {
    data object Start : Stage
    data object Reading : Stage
    data class Ready(val chosen: Chosen) : Stage
    data class Working(val chosen: Chosen, val plan: Plan, val attempt: Int, val done: Float, val began: Long) : Stage

    /** [saved] is null while an older phone still needs telling where to put [file]. */
    data class Done(val chosen: Chosen, val plan: Plan, val bytes: Long, val name: String, val file: File, val saved: Uri?) : Stage

    /** [chosen] is null if the video couldn't even be read. */
    data class Failed(val why: String, val chosen: Chosen?) : Stage
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore(app)
    private val shrinker = Shrinker(app)
    private var job: Job? = null

    val settings = store.settings
    var stage by mutableStateOf<Stage>(Stage.Start)
        private set

    init {
        shrinker.clean()
    }

    fun changeSettings(edit: (Settings) -> Settings) = store.change(edit)

    fun choose(uri: Uri) {
        job?.cancel()
        stage = Stage.Reading
        job = viewModelScope.launch {
            stage = try {
                Stage.Ready(withContext(Dispatchers.IO) { readVideo(getApplication(), uri) })
            } catch (e: Problem) {
                Stage.Failed(e.message.orEmpty(), null)
            }
        }
    }

    fun shrink(chosen: Chosen, plan: Plan) {
        job?.cancel()
        stage = Stage.Working(chosen, plan, 1, 0f, SystemClock.elapsedRealtime())
        job = viewModelScope.launch {
            stage = try {
                var began = SystemClock.elapsedRealtime()
                val file = shrinker.shrink(chosen, plan) { attempt, done ->
                    if (done == 0f) began = SystemClock.elapsedRealtime()
                    stage = Stage.Working(chosen, plan, attempt, done, began)
                }
                val name = "${chosen.video.name} ${sizeText(plan.target)}"
                val bytes = file.length()
                val saved = if (canSaveToGallery) withContext(Dispatchers.IO) { saveToGallery(getApplication(), file, name) { isActive } } else null
                if (saved != null) shrinker.clean()
                Stage.Done(chosen, plan, bytes, name, file, saved)
            } catch (e: Problem) {
                shrinker.clean()
                Stage.Failed(e.message.orEmpty(), chosen)
            }
        }
    }

    /** Only for phones too old to save to the gallery without asking. */
    fun saveTo(uri: Uri) {
        val done = stage as? Stage.Done ?: return
        job = viewModelScope.launch {
            stage = try {
                withContext(Dispatchers.IO) { copyTo(getApplication(), done.file, uri) }
                shrinker.clean()
                done.copy(saved = uri)
            } catch (e: Problem) {
                Stage.Failed(e.message.orEmpty(), done.chosen)
            }
        }
    }

    /** Stops the shrinking and goes back to choosing a size. */
    fun stop() {
        val working = stage as? Stage.Working ?: return
        job?.cancel()
        stage = Stage.Ready(working.chosen)
    }

    fun pickAgain(chosen: Chosen) {
        stage = Stage.Ready(chosen)
    }

    fun restart() {
        job?.cancel()
        shrinker.clean()
        stage = Stage.Start
    }
}
