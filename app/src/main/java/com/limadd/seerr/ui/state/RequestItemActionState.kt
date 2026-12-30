package com.limadd.seerr.ui.state

/**
 * Represents the asynchronous state of an action (approve/decline) on a specific media request item.
 */
enum class RequestItemActionState {
    IDLE,
    APPROVING,
    DECLINING,
    APPROVED,
    DECLINED,
    ERROR
}
