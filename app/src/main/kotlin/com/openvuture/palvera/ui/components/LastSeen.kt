package com.openvuture.palvera.ui.components

/** Not snapshot state: a write from the effect must not schedule another recomposition. */
class LastSeen<T>(var value: T)
