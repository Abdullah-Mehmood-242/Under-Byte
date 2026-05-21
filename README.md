# Under Byte

Under Byte is a secure, ephemeral chat application built with Jetpack Compose. It focuses on privacy and temporary communication by providing self-destructing rooms and messages.

## Features

- Ephemeral Chat Rooms: Create or join rooms that are temporary and can be set to expire.
- Real-time Communication: Instant messaging within active rooms.
- File and Media Sharing: Securely share images, videos, and other files.
- Media Preview: Built-in support for previewing images and playing videos using Media3.
- Privacy Focused: Automatic cleanup of local room data on application startup and room deletion.
- Modern UI: Fully built using Jetpack Compose with a focus on ease of use and Material 3 design.

## Technical Stack

- Language: Kotlin
- UI Framework: Jetpack Compose
- Navigation: Jetpack Navigation Compose
- Local Database: Room for storing room information and metadata locally.
- Networking: Retrofit and OkHttp for API communication.
- Media Handling: 
    - Coil for image loading.
    - Media3 (ExoPlayer) for video playback.
- Dependency Management: Gradle Version Catalog (libs.versions.toml).
- Dependency Injection: Manual Injection / ViewModel-centric architecture.

## Architecture

The project follows modern Android development practices with a focus on Clean Architecture principles and MVVM (Model-View-ViewModel).

- UI Layer: Composable screens (HomeScreen, ChatScreen, RoomListScreen, etc.) observing state from ViewModels.
- Domain/Data Layer: Repositories (e.g., RoomRepository) managing data flow between local Room database and remote services.

## Screens

- Welcome Screen: Introduction for first-time users.
- Home Screen: Central hub to create new rooms or join existing ones using a room code.
- Room List: Overview of all currently active or saved rooms on the device.
- Waiting Room: A transition screen for hosts waiting for guests to join.
- Chat Screen: The main interface for secure communication and file exchange.
- Media Preview: A dedicated screen to view shared media before sending or after receiving.

## Getting Started

### Prerequisites

- Android Studio Ladybug or newer.
- Android SDK 36 (Compile SDK).
- Minimum Android version: API 24 (Android 7.0).

### Installation

1. Clone the repository.
2. Open the project in Android Studio.
3. Sync the project with Gradle files.
4. Run the app on an emulator or a physical device.

## Build Configuration

The project uses Gradle 9.0.0 and Kotlin 2.0.21. Build features include Compose and KSP for Room.

## Contributing

This project was developed as part of a Final Year Project (FYP). For any inquiries or contributions, please contact the development team.
