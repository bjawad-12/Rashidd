package com.example.ui.state

import android.util.Log
import com.example.data.ai.AiErrorCategory
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiActionState<out T> {
    data object Idle : AiActionState<Nothing>
    data object Loading : AiActionState<Nothing>
    data class Success<T>(
        val data: T,
        val logId: String? = null,
        val logWarning: String? = null
    ) : AiActionState<T>
    data class Error(
        val message: String,
        val category: AiErrorCategory? = null
    ) : AiActionState<Nothing>
}

fun <T> Flow<T>.asUiStateFlow(
    scope: CoroutineScope,
    tag: String,
    fallbackErrorMessage: String = "تعذر تحميل البيانات من السحابة."
): StateFlow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) {
                throw error
            }
            val rootError = firestoreError ?: error
            Log.w(tag, "Error observing Firestore stream", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: fallbackErrorMessage))
        }
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )
