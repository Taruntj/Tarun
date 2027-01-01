package com.busyledger.app.core.security

enum class UserRole {
    ADMIN,
    ACCOUNTANT,
    SALESMAN,
    VIEWER
}

enum class AppPermission {
    VIEW_REPORTS,
    CREATE_VOUCHER,
    EDIT_VOUCHER,
    DELETE_VOUCHER,
    MANAGE_MASTERS,
    APPROVE_VOUCHERS,
    MANAGE_COMPANY_BACKUP
}

object RbacGuard {
    fun hasPermission(role: UserRole, permission: AppPermission): Boolean = when (role) {
        UserRole.ADMIN -> true
        UserRole.ACCOUNTANT -> permission != AppPermission.MANAGE_COMPANY_BACKUP
        UserRole.SALESMAN -> permission in setOf(
            AppPermission.CREATE_VOUCHER,
            AppPermission.MANAGE_MASTERS
        )
        UserRole.VIEWER -> permission == AppPermission.VIEW_REPORTS
    }
}
