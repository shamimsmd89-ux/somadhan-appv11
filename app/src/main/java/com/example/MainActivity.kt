package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.navigation.Screen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.PostProblemScreen
import com.example.ui.screens.ProblemDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PublicProfileReviewsScreen
import com.example.ui.screens.PublicProfileScreen
import com.example.ui.screens.RegisterScreen
import com.example.ui.screens.ReputationDetailScreen
import com.example.ui.screens.SolverBalanceWithdrawScreen
import com.example.ui.screens.SolverCompletedJobsScreen
import com.example.ui.screens.SolverKycScreen
import com.example.ui.screens.SolverReviewsScreen
import com.example.ui.screens.SolverSkillsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.UserInfoScreen
import com.example.ui.screens.UserProblemsScreen
import com.example.ui.screens.UserReviewsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.SomadhanBg
import com.example.ui.viewmodel.SomadhanViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = SomadhanBg
                ) {
                    SomadhanAppNavigation()
                }
            }
        }
    }
}

@Composable
fun SomadhanAppNavigation(
    viewModel: SomadhanViewModel = viewModel()
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route
    ) {
        // 1. Splash Screen
        composable(Screen.Splash.route) {
            SplashScreen(
                onNavigateNext = {
                    val destination = if (viewModel.currentUser.value != null) {
                        Screen.Home.route
                    } else {
                        Screen.Login.route
                    }
                    navController.navigate(destination) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                }
            )
        }

        // 2. Login Screen
        composable(Screen.Login.route) {
            LoginScreen(
                viewModel = viewModel,
                onNavigateToRegister = {
                    navController.navigate(Screen.Register.route)
                },
                onLoginSuccess = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            )
        }

        // 3. Register Screen
        composable(Screen.Register.route) {
            RegisterScreen(
                viewModel = viewModel,
                onNavigateToLogin = {
                    navController.popBackStack()
                },
                onRegisterSuccess = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Register.route) { inclusive = true }
                    }
                }
            )
        }

        val navigateBottomTab: (String) -> Unit = { route ->
            if (route == Screen.Home.route) {
                navController.navigate(Screen.Home.route) {
                    popUpTo(Screen.Home.route) {
                        inclusive = false
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            } else {
                navController.navigate(route) {
                    popUpTo(Screen.Home.route) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }

        val bottomNavRoutes = setOf("home", "dashboard", "messages", "profile", "solver_all_posts")
        val handleNavigation: (String) -> Unit = { route ->
            if (bottomNavRoutes.contains(route)) {
                navigateBottomTab(route)
            } else {
                navController.navigate(route)
            }
        }

        // 4. Home Screen (Bottom Nav: "home")
        composable(Screen.Home.route) {
            HomeScreen(
                viewModel = viewModel,
                onNavigate = handleNavigation,
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                },
                onPostProblemClick = {
                    navController.navigate(Screen.PostProblem.route)
                },
                onAdminClick = {
                    navController.navigate(Screen.AdminPanel.route)
                }
            )
        }

        // 5. Post Problem Screen
        composable(Screen.PostProblem.route) {
            PostProblemScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemCreated = {
                    navController.popBackStack()
                }
            )
        }

        // 6. Problem Detail Screen
        composable(
            route = Screen.ProblemDetail.route,
            arguments = listOf(navArgument("problemId") { type = NavType.StringType })
        ) { backStackEntry ->
            val problemId = backStackEntry.arguments?.getString("problemId") ?: ""
            ProblemDetailScreen(
                problemId = problemId,
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onOpenChat = { chatId ->
                    navController.navigate(Screen.Chat.createRoute(chatId))
                },
                onNavigateToKyc = {
                    navController.navigate(Screen.SolverKyc.route)
                },
                onNavigate = { route ->
                    navController.navigate(route)
                }
            )
        }

        // 7. Messages Screen (Bottom Nav: "messages")
        composable(Screen.Messages.route) {
            MessagesScreen(
                viewModel = viewModel,
                onNavigate = handleNavigation,
                onOpenChat = { problemId ->
                    navController.navigate(Screen.Chat.createRoute(problemId))
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                },
                onAdminClick = {
                    navController.navigate(Screen.AdminPanel.route)
                }
            )
        }

        // 8. Chat Screen
        composable(
            route = Screen.Chat.route,
            arguments = listOf(navArgument("problemId") { type = NavType.StringType })
        ) { backStackEntry ->
            val problemId = backStackEntry.arguments?.getString("problemId") ?: ""
            ChatScreen(
                problemId = problemId,
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 9. Dashboard Screen (Bottom Nav: "dashboard")
        composable(Screen.Dashboard.route) {
            DashboardScreen(
                viewModel = viewModel,
                onNavigate = handleNavigation,
                onNavigateToCompletedJobs = {
                    navController.navigate(Screen.SolverCompletedJobs.route)
                },
                onNavigateToWithdraw = {
                    navController.navigate(Screen.SolverBalanceWithdraw.route)
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                },
                onAdminClick = {
                    navController.navigate(Screen.AdminPanel.route)
                }
            )
        }

        // 10. Solver Completed Jobs Screen
        composable(Screen.SolverCompletedJobs.route) {
            SolverCompletedJobsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                }
            )
        }

        // 10b. Solver All Posts Screen
        composable(Screen.SolverAllPosts.route) {
            com.example.ui.screens.SolverAllPostsScreen(
                viewModel = viewModel,
                onNavigate = handleNavigation,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                }
            )
        }

        // 11. Profile Screen (Bottom Nav: "profile")
        composable(Screen.Profile.route) {
            ProfileScreen(
                viewModel = viewModel,
                onNavigate = handleNavigation,
                onLogout = {
                    viewModel.logout()
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onAdminClick = {
                    navController.navigate(Screen.AdminPanel.route)
                }
            )
        }

        // 12. User Info Screen
        composable(Screen.UserInfo.route) {
            UserInfoScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 13. User Problems Screen
        composable(Screen.UserProblems.route) {
            UserProblemsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                }
            )
        }

        // 13b. User Active Problems Screen
        composable(Screen.UserActiveProblems.route) {
            UserProblemsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                },
                initialTab = 0
            )
        }

        // 13c. User Completed Problems Screen
        composable(Screen.UserCompletedProblems.route) {
            UserProblemsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                },
                initialTab = 1
            )
        }

        // 14. User Reviews Screen
        composable(Screen.UserReviews.route) {
            UserReviewsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 15. Solver Skills Screen
        composable(Screen.SolverSkills.route) {
            SolverSkillsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 16. Solver KYC Screen
        composable(Screen.SolverKyc.route) {
            SolverKycScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 17. Solver Balance & Withdraw Screen
        composable(Screen.SolverBalanceWithdraw.route) {
            SolverBalanceWithdrawScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 18. Solver Reviews Screen
        composable(Screen.SolverReviews.route) {
            SolverReviewsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 19. Admin Panel Screen
        composable(Screen.AdminPanel.route) {
            AdminPanelScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 20. Public Profile Screen
        composable(
            route = Screen.PublicProfile.route,
            arguments = listOf(navArgument("userId") { type = NavType.StringType })
        ) { backStackEntry ->
            val userId = backStackEntry.arguments?.getString("userId") ?: ""
            PublicProfileScreen(
                userId = userId,
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onSeeAllReviewsClick = {
                    navController.navigate(Screen.PublicProfileReviews.createRoute(userId))
                },
                onNavigate = { route ->
                    navController.navigate(route)
                }
            )
        }

        // 21. Public Profile Reviews Screen
        composable(
            route = Screen.PublicProfileReviews.route,
            arguments = listOf(navArgument("userId") { type = NavType.StringType })
        ) { backStackEntry ->
            val userId = backStackEntry.arguments?.getString("userId") ?: ""
            PublicProfileReviewsScreen(
                userId = userId,
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                }
            )
        }

        // 22. Reputation Detail Screen
        composable(
            route = Screen.ReputationDetail.route,
            arguments = listOf(navArgument("userId") { type = NavType.StringType })
        ) { backStackEntry ->
            val userId = backStackEntry.arguments?.getString("userId") ?: ""
            val isOwnProfile = userId == viewModel.currentUser.value?.id
            ReputationDetailScreen(
                viewModel = viewModel,
                userId = userId,
                isOwnProfile = isOwnProfile,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
