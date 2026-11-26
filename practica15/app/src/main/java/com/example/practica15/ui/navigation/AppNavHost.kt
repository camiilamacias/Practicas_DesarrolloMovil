package com.example.practica15.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.practica15.fcm.PushMessageRepository
import com.example.practica15.notifications.DeepLinkParser
import com.example.practica15.notifications.DeepLinkTarget
import com.example.practica15.ui.screens.HomeScreen
import com.example.practica15.ui.screens.LocalDetailScreen
import com.example.practica15.ui.screens.PushDetailScreen

object AppRoutes {
    const val HOME = "home"
    const val LOCAL_DETAIL = "local_detail?uri={uri}"
    const val PUSH_DETAIL = "push_detail?uri={uri}"

    fun localDetailRoute(deepLinkUri: String): String =
        "local_detail?uri=${Uri.encode(deepLinkUri)}"

    fun pushDetailRoute(deepLinkUri: String): String =
        "push_detail?uri=${Uri.encode(deepLinkUri)}"
}

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    val fcmState by PushMessageRepository.fcmState.collectAsState()
    val pendingDeepLink by PushMessageRepository.pendingDeepLink.collectAsState()

    // Navegacion automatica cuando se toca una notificacion local (PendingIntent) o un Deep Link FCM
    LaunchedEffect(pendingDeepLink) {
        val target = pendingDeepLink ?: return@LaunchedEffect
        when (target) {
            is DeepLinkTarget.LocalDetail -> {
                navController.navigate(AppRoutes.localDetailRoute(target.deepLinkUri)) {
                    launchSingleTop = true
                }
            }

            is DeepLinkTarget.PushDetail -> {
                navController.navigate(AppRoutes.pushDetailRoute(target.deepLinkUri)) {
                    launchSingleTop = true
                }
            }
        }
        PushMessageRepository.consumeDeepLink()
    }

    NavHost(
        navController = navController,
        startDestination = AppRoutes.HOME
    ) {
        composable(route = AppRoutes.HOME) {
            HomeScreen(
                fcmState = fcmState,
                onOpenPushDetail = { pushDetail ->
                    navController.navigate(AppRoutes.pushDetailRoute(pushDetail.deepLinkUri))
                }
            )
        }

        composable(
            route = AppRoutes.LOCAL_DETAIL,
            arguments = listOf(
                navArgument("uri") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val rawUri = backStackEntry.arguments?.getString("uri").orEmpty()
            val detail = DeepLinkParser.parseUri(rawUri) as? DeepLinkTarget.LocalDetail
            LocalDetailScreen(
                detail = detail,
                onNavigateBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(AppRoutes.HOME) {
                            popUpTo(AppRoutes.HOME) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(
            route = AppRoutes.PUSH_DETAIL,
            arguments = listOf(
                navArgument("uri") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val rawUri = backStackEntry.arguments?.getString("uri").orEmpty()
            val detail = DeepLinkParser.parseUri(rawUri) as? DeepLinkTarget.PushDetail
            PushDetailScreen(
                detail = detail,
                onNavigateBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(AppRoutes.HOME) {
                            popUpTo(AppRoutes.HOME) { inclusive = true }
                        }
                    }
                }
            )
        }
    }
}
