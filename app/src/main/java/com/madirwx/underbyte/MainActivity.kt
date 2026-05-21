package com.madirwx.underbyte

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import java.net.URLEncoder
import java.net.URLDecoder
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.madirwx.underbyte.ui.screens.home.HomeScreen
import com.madirwx.underbyte.ui.screens.welcome.WelcomeScreen
import com.madirwx.underbyte.ui.theme.UnderByteTheme
import androidx.core.content.edit
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.madirwx.underbyte.ui.screens.waiting.ChatWaitingScreen
import com.madirwx.underbyte.ui.security.ChatResumeLockGate
import androidx.fragment.app.FragmentActivity

class MainActivity : FragmentActivity() {
    @SuppressLint("ComposableDestinationInComposeScope")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        val sharedPref = getSharedPreferences("UnderBytePrefs", MODE_PRIVATE)
        val isFirstRun = sharedPref.getBoolean("isFirstRun", true)
        val activityLifecycle = lifecycle

        setContent {
            UnderByteTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = navBackStackEntry?.destination?.route ?: ""
                    var needsChatUnlock by remember { mutableStateOf(false) }

                    DisposableEffect(activityLifecycle, navController) {
                        var stoppedWhileOnChat = false
                        val observer = LifecycleEventObserver { _, event ->
                            when (event) {
                                Lifecycle.Event.ON_STOP -> {
                                    val r =
                                        navController.currentBackStackEntry?.destination?.route ?: ""
                                    stoppedWhileOnChat = r.startsWith("chat/")
                                }

                                Lifecycle.Event.ON_START -> {
                                    if (stoppedWhileOnChat) {
                                        needsChatUnlock = true
                                        stoppedWhileOnChat = false
                                    }
                                }

                                else -> {}
                            }
                        }
                        activityLifecycle.addObserver(observer)
                        onDispose { activityLifecycle.removeObserver(observer) }
                    }

                    LaunchedEffect(currentRoute) {
                        if (!currentRoute.startsWith("chat/")) {
                            needsChatUnlock = false
                        }
                    }

                    val startDestination = if (isFirstRun) "welcome" else "home"

                    Box(modifier = Modifier.fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = startDestination
                        ) {
                        composable(
                            "welcome"
                        ) {
                            WelcomeScreen(
                                onGetStartedClick = {
                                    sharedPref.edit {
                                        putBoolean("isFirstRun", false)
                                    }
                                    navController.navigate("home")
                                    {
                                        popUpTo("welcome")
                                        {
                                            inclusive = true
                                        }
                                    }
                                }
                            )
                        }
                        composable("room_list") {
                            val homeViewModel = androidx.lifecycle.viewmodel.compose.viewModel<com.madirwx.underbyte.ui.viewmodel.HomeViewModel>()
                            val rooms by homeViewModel.savedRooms.collectAsState(initial = emptyList())
                            
                            com.madirwx.underbyte.ui.screens.home.RoomListScreen(
                                rooms = rooms,

                                onBackClick = {
                                    // Delete all rooms when going back from Room List
                                    homeViewModel.deleteAllRooms {
                                        if (!navController.popBackStack("home", false)) {
                                            navController.navigate("home") {
                                                launchSingleTop = true
                                            }
                                        }
                                    }
                                },
                                onCreateNewRoom = {
                                    if (!navController.popBackStack("home", false)) {
                                        navController.navigate("home") {
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                onRoomClick = { room ->
                                    homeViewModel.markRoomAsRead(room.roomCode)
                                    // Rejoin as the stored user (Host or Guest)
                                    navController.navigate("chat/${room.roomCode}/${room.myUserName}")
                                }
                            )
                        }
                        composable("home") {
                            val homeViewModel =
                                androidx.lifecycle.viewmodel.compose.viewModel<com.madirwx.underbyte.ui.viewmodel.HomeViewModel>()
                                
                            // State to hold join error
                            var joinError by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }

                            HomeScreen(
                                isCreatingRoom = homeViewModel.isRoomCreationLoading,
                                joinError = joinError,
                                onDismissError = { joinError = null },
                                onResetLoading = { homeViewModel.resetLoadingState() },
                                createRoomSuccess = homeViewModel.isRoomCreationSuccess,
                                onResetCreateRoomSuccess = { homeViewModel.resetLoadingState() },
                                createRoomError = homeViewModel.createRoomError,
                                onDismissCreateRoomError = { homeViewModel.resetLoadingState() },
                                onMyRoomsClick = {
                                    navController.navigate("room_list") {
                                        launchSingleTop = true
                                    }
                                },
                                onCreateRoom = { username, roomTimeout, messageTimer, roomCode ->
                                    homeViewModel.createRoom(
                                        username = username,
                                        roomTimeout = roomTimeout,
                                        messageTimer = messageTimer,
                                        roomCode = roomCode,
                                        onSuccess = {
                                            navController.navigate("waiting/$roomCode")
                                        },
                                        onFailure = {
                                            // Optional: Handle create error
                                        }
                                    )
                                },
                                onJoinRoom = { username, roomCode ->
                                    homeViewModel.joinRoom(
                                        roomCode = roomCode,
                                        username = username,
                                        onSuccess = {
                                            navController.navigate("chat/$roomCode/$username")
                                        },
                                        onFailure = { error ->
                                            joinError = error.message ?: "Failed to join room. Please check the room code."
                                        }
                                    )
                                }
                            )
                        }
                        composable(
                            "waiting/{roomCode}",
                            arguments = listOf(navArgument("roomCode") {
                                type = NavType.StringType
                            })
                        ) { backStackEntry ->
                            val roomCode = backStackEntry.arguments?.getString("roomCode") ?: ""
                            val waitingViewModel =
                                androidx.lifecycle.viewmodel.compose.viewModel<com.madirwx.underbyte.ui.viewmodel.WaitingViewModel>()

                            // Start observing for guest joining
                            LaunchedEffect(key1 = roomCode) {
                                waitingViewModel.startObservingRoom(roomCode) { room ->
                                    // When room becomes active, navigate to chat ONLY if not already there
                                    val currentRoute = navController.currentBackStackEntry?.destination?.route
                                    if (currentRoute?.startsWith("chat") != true) {
                                         // Use REAL host name from the room object
                                         navController.navigate("chat/$roomCode/${room.hostName}") {
                                             // Pop "waiting" screen so Back goes to Home/RoomList
                                             popUpTo("waiting/$roomCode") { inclusive = true }
                                         }
                                    } 
                                }
                            }

                            ChatWaitingScreen(
                                roomCode = roomCode,
                                onBackClick = {
                                    // Go to Room List without deleting (for future use if needed)
                                    navController.navigate("room_list") {
                                        popUpTo("room_list") { inclusive = true }
                                        launchSingleTop = true
                                    }
                                },
                                onDeleteAndBack = {
                                    // Delete room and go to home when user backs out before anyone joins
                                    android.util.Log.d(
                                        "MainActivity",
                                        "onDeleteAndBack triggered for room: $roomCode. Deleting room."
                                    )
                                    waitingViewModel.deleteRoom(roomCode) {
                                        navController.navigate("home") {
                                            popUpTo("home") { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                }
                            )
                        }
                        composable(
                            "chat/{roomCode}/{username}",
                            arguments = listOf(
                                navArgument("roomCode") { type = NavType.StringType },
                                navArgument("username") { type = NavType.StringType }
                            )
                        ) { backStackEntry ->
                            val roomCode = backStackEntry.arguments?.getString("roomCode") ?: ""
                            val username = backStackEntry.arguments?.getString("username") ?: ""
                            
                            val chatViewModel = androidx.lifecycle.viewmodel.compose.viewModel<com.madirwx.underbyte.ui.viewmodel.ChatViewModel>()
                            val messages by chatViewModel.messages.collectAsState()
                            val isRoomDeleted by chatViewModel.isRoomDeleted.collectAsState()
                            val uploadingMedia by chatViewModel.uploadingMedia.collectAsState()
                            val downloadingMedia by chatViewModel.downloadingMedia.collectAsState()
                            val localMediaPaths by chatViewModel.localMediaPaths.collectAsState()
                            val currentRoom by chatViewModel.currentRoom.collectAsState()
                            val mediaOpenedTimestamps by chatViewModel.mediaOpenedTimestamps.collectAsState()
                            val replyingToMessage by chatViewModel.replyingToMessage.collectAsState()
                            val uploadErrorMessage by chatViewModel.uploadErrorMessage.collectAsState()

                            LaunchedEffect(roomCode) {
                                chatViewModel.startListeningIncluding(roomCode, username)
                            }
                            
                            // Observe upload result from Preview Screen
                            val savedStateHandle = backStackEntry.savedStateHandle
                            val uploadUri = savedStateHandle.get<String>("upload_uri")
                            if (uploadUri != null) {
                                val uploadType = savedStateHandle.get<String>("upload_type") ?: "other"
                                LaunchedEffect(uploadUri) {
                                    chatViewModel.uploadAndSend(roomCode, username, android.net.Uri.parse(uploadUri), uploadType)
                                    savedStateHandle.remove<String>("upload_uri")
                                }
                            }
                            
                            com.madirwx.underbyte.ui.screens.chat.ChatScreen(
                                roomCode = roomCode,
                                currentUser = username,
                                currentRoom = currentRoom,
                                messages = messages,
                                isRoomDeleted = isRoomDeleted,
                                uploadingMedia = uploadingMedia,
                                downloadingMedia = downloadingMedia,
                                localMediaPaths = localMediaPaths,
                                mediaOpenedTimestamps = mediaOpenedTimestamps,
                                replyingToMessage = replyingToMessage,
                                onReplyMessage = { msg: com.madirwx.underbyte.data.model.Message? -> chatViewModel.setReplyingTo(msg) },
                                uploadErrorMessage = uploadErrorMessage,
                                onUploadErrorShown = { chatViewModel.clearUploadError() },
                                onBackClick = {
                                    if (!navController.popBackStack("room_list", false)) {
                                        navController.navigate("room_list") {
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                onLeaveRoom = {
                                    if (!isRoomDeleted) {
                                        chatViewModel.deleteRoom(roomCode)
                                    }
                                    if (!navController.popBackStack("room_list", false)) {
                                        navController.navigate("room_list") {
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                onRoomDeletedByOther = {
                                    if (!navController.popBackStack("room_list", false)) {
                                        navController.navigate("room_list") {
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                onSendMessage = { message ->
                                    chatViewModel.sendMessage(roomCode, username, message)
                                },
                                onFileSelected = { uri, type, name ->
                                    val encodedUri = URLEncoder.encode(uri.toString(), "UTF-8")
                                    val encodedName = URLEncoder.encode(name, "UTF-8") // Encode name to be safe
                                    navController.navigate("preview/$encodedUri/$type/$encodedName")
                                },
                                onDownloadMedia = { url, room, type -> 
                                    chatViewModel.downloadMediaManually(url, room, type)
                                },
                                onMediaOpened = { messageKey, localPath, type ->
                                    chatViewModel.markMediaOpened(applicationContext, messageKey, localPath, type)
                                },
                                onMediaClick = { url, type, name ->
                                    val encodedUri = URLEncoder.encode(url, "UTF-8")
                                    val encodedName = URLEncoder.encode("Attachment", "UTF-8")
                                    navController.navigate("preview/$encodedUri/$type/$encodedName?viewOnly=true")
                                },
                                onMessageExpired = { msgId, url, isMe ->
                                    chatViewModel.purgeExpiredMedia(msgId, url, isMe)
                                }
                            )
                        }
                        // ── Preview Screen ──────────────────────────────────────────────
                        composable(
                            "preview/{fileUri}/{fileType}/{fileName}?viewOnly={viewOnly}",
                            arguments = listOf(
                                navArgument("fileUri") { type = NavType.StringType },
                                navArgument("fileType") { type = NavType.StringType },
                                navArgument("fileName") { type = NavType.StringType },
                                navArgument("viewOnly") { type = NavType.BoolType; defaultValue = false }
                            )
                        ) { backStackEntry ->
                            val fileUriString = backStackEntry.arguments?.getString("fileUri") ?: ""
                            val fileType = URLDecoder.decode(
                                backStackEntry.arguments?.getString("fileType") ?: "other",
                                "UTF-8"
                            )
                            val fileName = URLDecoder.decode(
                                backStackEntry.arguments?.getString("fileName") ?: "File",
                                "UTF-8"
                            )
                            val viewOnly = backStackEntry.arguments?.getBoolean("viewOnly") ?: false
                            
                            val fileUri = android.net.Uri.parse(fileUriString)
                            
                            com.madirwx.underbyte.ui.screens.chat.FilePreviewScreen(
                                fileUri = fileUri,
                                fileType = fileType,
                                fileName = fileName,
                                viewOnly = viewOnly,
                                onBackClick = { navController.popBackStack() },
                                onSendClick = { selectedUri, selectedType, selectedName ->
                                    // Set result for ChatScreen to pick up
                                    navController.previousBackStackEntry?.savedStateHandle?.apply {
                                        set("upload_uri", selectedUri.toString())
                                        set("upload_type", selectedType)
                                        set("upload_name", selectedName)
                                    }
                                    navController.popBackStack()
                                }
                            )
                        }
                    }

                        if (needsChatUnlock && currentRoute.startsWith("chat/")) {
                            ChatResumeLockGate(onUnlocked = { needsChatUnlock = false })
                        }
                    }
                }
            }
        }
    }
}