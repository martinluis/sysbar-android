package com.lcmm.sysbar.android

import android.os.Bundle
import androidx.annotation.IdRes
import androidx.navigation.NavController
import androidx.navigation.NavDirections
import androidx.navigation.NavOptions

fun NavController.navigateWithAnimation(
    @IdRes destinationId: Int,
    args: Bundle? = null,
    forward: Boolean = true,
    clearBackStack: Boolean = false,
    popUpTo: Int? = null,
    inclusive: Boolean = false,
) {
    if (currentDestination?.id == destinationId) return

    val navOptions = NavOptions.Builder()
        .setLaunchSingleTop(true)
        .setRestoreState(true)
        .apply {
            if (clearBackStack && popUpTo != null) {
                setPopUpTo(popUpTo, inclusive, false)
            }
        }
        .also { builder ->
            if (forward) {
                builder.setEnterAnim(R.anim.slide_in)
                builder.setExitAnim(R.anim.fade_out)
                builder.setPopEnterAnim(R.anim.fade_in)
                builder.setPopExitAnim(R.anim.slide_out)
            } else {
                builder.setEnterAnim(R.anim.slide_out)
                builder.setExitAnim(R.anim.fade_in)
                builder.setPopEnterAnim(R.anim.fade_out)
                builder.setPopExitAnim(R.anim.slide_in)
            }
        }
        .build()

    navigate(destinationId, args, navOptions)
}

fun NavController.navigateWithAnimation(
    directions: NavDirections,
    forward: Boolean = true,
) {
    navigateWithAnimation(
        destinationId = directions.actionId,
        args = directions.arguments,
        forward = forward
    )
}

fun NavController.navigateToRoot(@IdRes destinationId: Int, currentRootId: Int? = null) {
    navigate(destinationId) {
        if (currentRootId != null) {
            popUpTo(currentRootId) { inclusive = true }
        }
        launchSingleTop = true
        restoreState = true
    }
}

