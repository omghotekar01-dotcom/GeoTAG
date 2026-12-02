package com.example.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.AppDatabase
import com.example.data.location.LocationTracker
import com.example.data.media.PhotoProcessor
import com.example.data.preferences.StampPreferencesRepository
import com.example.data.repository.PhotoRepository
import com.example.ui.camera.CameraScreen
import com.example.ui.camera.CameraViewModel
import com.example.ui.detail.PhotoDetailScreen
import com.example.ui.gallery.GalleryScreen
import com.example.ui.gallery.GalleryViewModel
import kotlinx.serialization.Serializable

@Serializable
object CameraRoute

@Serializable
object GalleryRoute

@Serializable
data class PhotoDetailRoute(val photoId: Long)

@Composable
fun TerraStampApp() {
    val context = LocalContext.current.applicationContext
    val navController = rememberNavController()

    val dependencies = remember(context) {
        val db = AppDatabase.getInstance(context)
        val photoProcessor = PhotoProcessor(context)
        val photoRepository = PhotoRepository(db.photoDao(), photoProcessor)
        val locationTracker = LocationTracker(context)
        val stampPreferences = StampPreferencesRepository(context)
        AppContainer(
            locationTracker = locationTracker,
            stampPreferences = stampPreferences,
            photoRepository = photoRepository
        )
    }

    val cameraViewModel: CameraViewModel = viewModel(
        factory = CameraViewModel.Factory(
            context = context,
            locationTracker = dependencies.locationTracker,
            stampPreferences = dependencies.stampPreferences,
            photoRepository = dependencies.photoRepository
        )
    )

    val galleryViewModel: GalleryViewModel = viewModel(
        factory = GalleryViewModel.Factory(
            photoRepository = dependencies.photoRepository,
            locationTracker = dependencies.locationTracker
        )
    )

    NavHost(
        navController = navController,
        startDestination = CameraRoute
    ) {
        composable<CameraRoute> {
            CameraScreen(
                viewModel = cameraViewModel,
                onNavigateToGallery = {
                    navController.navigate(GalleryRoute)
                }
            )
        }

        composable<GalleryRoute> {
            GalleryScreen(
                viewModel = galleryViewModel,
                onBackToCamera = {
                    navController.popBackStack()
                },
                onPhotoClick = { photoId ->
                    navController.navigate(PhotoDetailRoute(photoId = photoId))
                }
            )
        }

        composable<PhotoDetailRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<PhotoDetailRoute>()
            PhotoDetailScreen(
                initialPhotoId = route.photoId,
                viewModel = galleryViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}

private data class AppContainer(
    val locationTracker: LocationTracker,
    val stampPreferences: StampPreferencesRepository,
    val photoRepository: PhotoRepository
)
