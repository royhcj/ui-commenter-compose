package io.github.royhcj.uicommenter.model

import androidx.compose.runtime.Immutable

/** No-op twin of the real [SourceContext]; identical public shape (spec §9.1). */
@Immutable
data class SourceContext(
    val fileName: String? = null,
    val packageHash: Int? = null,
    val name: String? = null,
)
