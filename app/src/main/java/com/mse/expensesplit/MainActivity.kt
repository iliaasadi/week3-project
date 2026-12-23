package com.mse.expensesplit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mse.expensesplit.ui.screens.AddExpenseScreen
import com.mse.expensesplit.ui.screens.GroupScreen
import com.mse.expensesplit.ui.screens.HomeScreen
import com.mse.expensesplit.ui.theme.ExpenseSplitTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ExpenseSplitTheme {
                val navController = rememberNavController()
                NavHost(navController = navController, startDestination = "home") {
                    composable("home") {
                        HomeScreen(onGroupClick = { groupId ->
                            navController.navigate("group/$groupId")
                        })
                    }
                    composable("group/{groupId}") { backStackEntry ->
                        val groupId = backStackEntry.arguments?.getString("groupId").orEmpty()
                        GroupScreen(
                            groupId = groupId,
                            onBack = { navController.popBackStack() },
                            onAddExpense = { navController.navigate("expense/$groupId") }
                        )
                    }
                    composable("expense/{groupId}") { backStackEntry ->
                        AddExpenseScreen(
                            groupId = backStackEntry.arguments?.getString("groupId").orEmpty(),
                            onBack = { navController.popBackStack() },
                            onSaved = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
