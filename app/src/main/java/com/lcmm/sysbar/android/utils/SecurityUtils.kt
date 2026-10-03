package com.lcmm.sysbar.android.utils

import com.lcmm.sysbar.android.enums.Role

class SecurityUtils { companion object {

    /**
     * Checks if the user has the required role or is an admin.
     */
    fun hasPermissions(roles: Set<Role>, role: Role ): Boolean {
        return roles.contains(role) || roles.contains(Role.ADMIN)
    }

    /**
     * Checks if the user has any of the allowed roles.
     */
    fun hasPermissions(userRoles: Set<Role>, allowedRoles: Set<Role>): Boolean {
        for (role in allowedRoles) {
            if (userRoles.contains(role) || userRoles.contains(Role.ADMIN)) {
                return true
            }
        }
        return false
    }
}}