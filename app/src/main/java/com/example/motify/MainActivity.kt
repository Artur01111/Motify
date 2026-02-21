package com.example.motify

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.navOptions
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as? NavHostFragment
            ?: throw IllegalStateException("NavHostFragment not found!")

        val navController = navHostFragment.navController
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)

        bottomNav.setOnItemSelectedListener { item ->
            val nextId = item.itemId
            val currentId = navController.currentDestination?.id

            if (nextId != currentId) {
                val getPos = { id: Int? ->
                    when (id) {
                        R.id.mainFragment -> 0
                        R.id.tasksFragment -> 1
                        R.id.socialFragment -> 2
                        else -> 0
                    }
                }

                val currentPos = getPos(currentId)
                val nextPos = getPos(nextId)

                val options = navOptions {
                    anim {
                        if (nextPos > currentPos) {
                            enter = R.anim.slide_in_right
                            exit = R.anim.slide_out_left
                            popEnter = R.anim.slide_in_left
                            popExit = R.anim.slide_out_right
                        } else {
                            enter = R.anim.slide_in_left
                            exit = R.anim.slide_out_right
                            popEnter = R.anim.slide_in_right
                            popExit = R.anim.slide_out_left
                        }
                    }

                    launchSingleTop = true
                    restoreState = false

                    if (nextId != R.id.mainFragment) {
                        popUpTo(navController.graph.startDestinationId) {
                            saveState = true
                        }
                    } else {
                        popUpTo(R.id.mainFragment) {
                            inclusive = true
                        }
                    }
                }

                navController.navigate(nextId, null, options)
            }
            true
        }
    }
}