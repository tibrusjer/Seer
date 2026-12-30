package com.limadd.seerr.data.model

enum class RequestStatus(val code: Int) {
    PENDING(1),
    APPROVED(2),
    DECLINED(3),
    FAILED(4),
    COMPLETED(5),
    UNKNOWN(0);

    companion object {
        fun fromCode(code: Int?): RequestStatus {
            return entries.find { it.code == code } ?: UNKNOWN
        }
    }
}

/** How far a request has come, combining its own status with that of the media. */
enum class RequestProgress(val label: String) {
    PENDING("Pending approval"),
    APPROVED("Approved"),
    DECLINED("Declined"),
    FAILED("Failed"),
    AVAILABLE("Available"),
    REMOVED("Removed from library"),
    UNKNOWN("Unknown status")
}
