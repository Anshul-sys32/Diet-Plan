package com.anshul.dietplan.ui.about

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anshul.dietplan.BuildConfig
import com.anshul.dietplan.data.updates.ReleaseCheck
import com.anshul.dietplan.data.updates.ReleaseFailure
import com.anshul.dietplan.data.updates.ReleaseInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.IOException
import java.time.LocalDateTime

data class UpdateState(
    val checking: Boolean = false,
    val release: ReleaseInfo? = null,
    val checked: LocalDateTime? = null,
    val error: String? = null
)

class UpdatesViewModel : ViewModel() {
    private val state = MutableStateFlow(UpdateState())
    val updates = state.asStateFlow()

    fun check() {
        if (state.value.checking) return
        state.value = UpdateState(checking = true)
        viewModelScope.launch {
            val invalid = "Couldn’t read the latest version. View releases on GitHub."
            state.value = try {
                val result = withContext(Dispatchers.IO) { ReleaseCheck.fetch(BuildConfig.VERSION_NAME) }
                UpdateState(release = result, checked = LocalDateTime.now())
            } catch (e: ReleaseFailure) {
                UpdateState(error = when (e.code) {
                    404 -> "No published release was found."
                    403, 429 -> "GitHub limited update checks. Try again later."
                    else -> "GitHub is unavailable right now. Try again later."
                })
            } catch (_: IOException) {
                UpdateState(error = "Couldn’t reach GitHub. Check your connection and try again.")
            } catch (_: JSONException) {
                UpdateState(error = invalid)
            } catch (_: IllegalArgumentException) {
                UpdateState(error = invalid)
            }
        }
    }
}
