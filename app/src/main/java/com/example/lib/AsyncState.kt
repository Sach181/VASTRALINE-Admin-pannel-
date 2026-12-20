package com.example.lib

sealed interface AsyncState<out T> {
    data object Loading : AsyncState<Nothing>
    data class Success<T>(val data: T) : AsyncState<T>
    data class Error(val message: String) : AsyncState<Nothing>
}

enum class ToastType {
    SUCCESS,
    ERROR,
    INFO,
}

data class ToastMessage(
    val id: Long = System.currentTimeMillis(),
    val text: String,
    val type: ToastType = ToastType.SUCCESS,
)

enum class SortDirection {
    ASC,
    DESC,
}
