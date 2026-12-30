package com.limadd.seerr.data.model

enum class RequestStatus(val code: Int) {
    PENDING(1),
    APPROVED(2),
    DECLINED(3),
    UNKNOWN(0);

    companion object {
        fun fromCode(code: Int?): RequestStatus {
            return entries.find { it.code == code } ?: UNKNOWN
        }
    }
}
