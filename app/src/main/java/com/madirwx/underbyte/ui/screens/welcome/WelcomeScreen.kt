package com.madirwx.underbyte.ui.screens.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.NoAccounts
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.madirwx.underbyte.ui.theme.UnderByteGreen

@Composable
fun WelcomeScreen(
    onGetStartedClick: () -> Unit = {})
{
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isCompact = maxWidth < 360.dp || maxHeight < 700.dp
        val horizontalPadding: Dp = if (isCompact) 14.dp else 24.dp
        val logoSize: Dp = if (isCompact) 64.dp else 80.dp
        val logoIconSize: Dp = if (isCompact) 32.dp else 40.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        // Scrollable Top Section
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(if (isCompact) 24.dp else 48.dp))

            // Header Icon
            Box(
                modifier = Modifier
                    .size(logoSize)
                    .clip(RoundedCornerShape(16.dp))
                    .background(UnderByteGreen),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Adjust,
                    contentDescription = "Logo",
                    tint = Color.White,
                    modifier = Modifier.size(logoIconSize)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Title
            Text(
                text = "Under Byte",
                style = if (isCompact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            // Subtitle
            Text(
                text = "Privacy-Conscious Temporary Chat",
                style = MaterialTheme.typography.titleMedium,
                color = UnderByteGreen,
                textAlign = TextAlign.Center
            )
            Text(
                text = "with Steganography",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Features
            FeatureCard(
                icon = Icons.Default.NoAccounts,
                title = "No Registration Required",
                description = "Use temporary anonymous usernames. No phone number, email, or personal data needed."
            )
            Spacer(modifier = Modifier.height(16.dp))

            FeatureCard(
                icon = Icons.Default.Timer,
                title = "Auto-Delete Messages",
                description = "Set expiration timers (5s to 5m). Messages vanish permanently from all devices."
            )
            Spacer(modifier = Modifier.height(16.dp))

            FeatureCard(
                icon = Icons.Default.Visibility,
                title = "LSB Steganography",
                description = "Hide secret messages inside images using Least Significant Bit encoding."
            )
            Spacer(modifier = Modifier.height(16.dp))

            FeatureCard(
                icon = Icons.Default.SdStorage,
                title = "Zero Data Storage",
                description = "No chat history, backups, or metadata stored on servers or devices."
            )

            Spacer(modifier = Modifier.height(32.dp))
        }

        // Fixed Bottom Section
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Button
            Button(
                onClick = onGetStartedClick,
                colors = ButtonDefaults.buttonColors(containerColor = UnderByteGreen),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCompact) 46.dp else 50.dp)
            ) {
                Text(
                    text = "Get Started",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White // Keep white explicitly for contrast on Green
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Fixed Footer
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = if (isCompact) 8.dp else 16.dp)
            ) {
                Text(
                    text = "Created by • Team Shadow",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
    }
}

@Composable
fun FeatureCard(
    icon: ImageVector,
    title: String,
    description: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = UnderByteGreen,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun WelcomeScreenPreview() {
    MaterialTheme {
        WelcomeScreen()
    }
}
