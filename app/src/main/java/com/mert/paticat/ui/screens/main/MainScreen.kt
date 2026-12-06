package com.mert.paticat.ui.screens.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.mert.paticat.MainViewModel
import com.mert.paticat.ui.navigation.PatiCatNavHost
import com.mert.paticat.ui.theme.Kittie

@Composable
fun MainScreen(viewModel: MainViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val start by viewModel.startDestination.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(Kittie.colors.paper)) {
        val destination = start ?: return@Box
        PatiCatNavHost(navController = navController, startDestination = destination)
    }
}
