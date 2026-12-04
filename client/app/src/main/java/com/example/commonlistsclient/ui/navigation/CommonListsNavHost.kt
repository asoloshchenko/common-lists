package com.example.commonlistsclient.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.commonlistsclient.ui.listdetail.ListDetailScreen
import com.example.commonlistsclient.ui.lists.ListsScreen

/**
 * Маршруты приложения в одном месте.
 * list/{listId} — параметр подставляется при переходе, а не передаётся объектом:
 * экран сам подпишется на данные по id.
 */
object Routes {
    const val LISTS = "lists"
    const val LIST_DETAIL = "list"

    fun listDetail(listId: String): String = "$LIST_DETAIL/$listId"
}

/** Длительность перехода. 200–250 мс — движение читается, но не задерживает. */
private const val NAV_DURATION_MS = 250

/** Насколько уезжает уходящий экран: четверть ширины, чтобы был эффект глубины. */
private const val PARALLAX_DIVIDER = 4

@Composable
fun CommonListsNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(
        navController = navController,
        startDestination = Routes.LISTS,
        // вперёд: новый экран выезжает справа, старый уходит влево на четверть
        enterTransition = {
            slideInHorizontally(animationSpec = tween(NAV_DURATION_MS)) { fullWidth -> fullWidth }
        },
        exitTransition = {
            slideOutHorizontally(animationSpec = tween(NAV_DURATION_MS)) { fullWidth ->
                -fullWidth / PARALLAX_DIVIDER
            }
        },
        // назад: экран, на который вернулись, въезжает слева, текущий уходит вправо
        popEnterTransition = {
            slideInHorizontally(animationSpec = tween(NAV_DURATION_MS)) { fullWidth ->
                -fullWidth / PARALLAX_DIVIDER
            }
        },
        popExitTransition = {
            slideOutHorizontally(animationSpec = tween(NAV_DURATION_MS)) { fullWidth -> fullWidth }
        },
    ) {
        composable(Routes.LISTS) {
            ListsScreen(
                onOpenList = { listId -> navController.navigate(Routes.listDetail(listId)) },
            )
        }

        composable("${Routes.LIST_DETAIL}/{listId}") { entry ->
            val listId = entry.arguments?.getString("listId").orEmpty()
            ListDetailScreen(
                listId = listId,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
