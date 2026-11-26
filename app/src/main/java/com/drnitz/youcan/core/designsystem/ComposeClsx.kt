package com.drnitz.youcan.core.designsystem

import androidx.compose.ui.Modifier

inline fun Modifier.cn(
    condition: Boolean,
    activeModifier: Modifier.() -> Modifier
): Modifier = if (condition) this.activeModifier() else this

inline fun Modifier.cn(
    condition: Boolean,
    ifTrue: Modifier.() -> Modifier,
    ifFalse: Modifier.() -> Modifier
): Modifier = if (condition) this.ifTrue() else this.ifFalse()
