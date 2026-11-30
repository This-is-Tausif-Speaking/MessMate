package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.LoginRole
import com.example.ui.components.CleanCard
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.DangerSoft
import com.example.ui.theme.NeutralCanvas
import com.example.ui.theme.NeutralWhite
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PrimaryCoral
import com.example.ui.theme.PrimaryCoralSoft
import com.example.ui.theme.SecondarySlate
import com.example.ui.theme.SecondarySlateSoft
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.AuthHelper
import com.example.util.ImageUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun RoleAuthScreen(
    selectedRole: LoginRole,
    onSelectRole: (LoginRole) -> Unit,
    onPersistRoleBeforeSignIn: suspend (LoginRole) -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NeutralCanvas)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ClipHeroIllustration()
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "MessMate",
                style = MaterialTheme.typography.displaySmall,
                color = SecondarySlate
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Daily meals, shared bazaar costs & automated monthly settlement",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            CleanCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Choose Login Portal",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RoleChoiceChip(
                            title = "User Login",
                            subtitle = "View ledger & request meals",
                            icon = Icons.Default.Person,
                            selected = selectedRole == LoginRole.USER,
                            onClick = { onSelectRole(LoginRole.USER) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("role_user_login_tab")
                        )
                        RoleChoiceChip(
                            title = "Manager Login",
                            subtitle = "Admin & monthly controls",
                            icon = Icons.Default.AdminPanelSettings,
                            selected = selectedRole == LoginRole.MANAGER,
                            onClick = { onSelectRole(LoginRole.MANAGER) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("role_manager_login_tab")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selectedRole == LoginRole.MANAGER) SecondarySlateSoft else PrimaryCoralSoft
                    ) {
                        Text(
                            text = if (selectedRole == LoginRole.MANAGER) {
                                "Manager Login is strictly verified by your Gmail account. Only the active Mess Manager (or a new mess creator) can enter the Admin portal."
                            } else {
                                "Sign in with your Gmail account, set your name & profile photo, and track your payments, meals, and ON/OFF requests."
                            },
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = DangerSoft
                        ) {
                            Text(
                                text = errorMessage!!,
                                modifier = Modifier.padding(10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = DangerCrimson
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            scope.launch {
                                onPersistRoleBeforeSignIn(selectedRole)
                                AuthHelper.onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isLoading = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isLoading = false
                                        errorMessage = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isLoading = false
                                    }
                                )
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedRole == LoginRole.MANAGER) SecondarySlate else PrimaryCoral
                        )
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = NeutralWhite,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = if (selectedRole == LoginRole.MANAGER) {
                                    "Continue as Manager with Google"
                                } else {
                                    "Continue as User with Google"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipHeroIllustration() {
    Surface(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, OutlineSubtle),
        color = NeutralWhite
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_mess_hero_1796042399821),
            contentDescription = "MessMate shared dining and expense illustration",
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
private fun RoleChoiceChip(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) NeutralWhite else NeutralCanvas,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) PrimaryCoral else OutlineSubtle
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) PrimaryCoral else TextSecondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
fun ProfileSetupScreen(
    isBusy: Boolean,
    onSaveProfile: (name: String, photoData: String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val currentUser = Firebase.auth.currentUser
    var name by remember { mutableStateOf(currentUser?.displayName.orEmpty()) }
    var photoData by remember { mutableStateOf(currentUser?.photoUrl?.toString().orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = ImageUtils.encodeUriToCompressedBase64(context, uri)
            if (encoded != null) {
                photoData = encoded
                validationError = null
            } else {
                validationError = "Could not process selected photo. Try another image."
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NeutralCanvas)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        CleanCard(modifier = Modifier.widthIn(max = 500.dp)) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Complete Your Profile",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Name and profile photo are required so the Mess Manager can identify your account immediately.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                Box(contentAlignment = Alignment.BottomEnd) {
                    MemberAvatar(
                        name = name.ifBlank { "Member" },
                        photoData = photoData,
                        size = 96.dp
                    )
                    Surface(
                        shape = CircleShape,
                        color = PrimaryCoral,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("pick_profile_photo_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Pick photo",
                                tint = NeutralWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("choose_photo_button")
                ) {
                    Text(if (photoData.isBlank()) "Select Profile Photo (Required)" else "Change Profile Photo")
                }

                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        validationError = null
                    },
                    label = { Text("Your Full Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input")
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Gmail: ${currentUser?.email.orEmpty()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!validationError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerCrimson
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = {
                        val trimmed = name.trim()
                        when {
                            trimmed.isEmpty() -> validationError = "Please enter your name."
                            photoData.isBlank() -> validationError = "Please select a profile photo to continue."
                            else -> onSaveProfile(trimmed, photoData)
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_profile_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NeutralWhite, strokeWidth = 2.dp)
                    } else {
                        Text("Save & Continue")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sign Out")
                }
            }
        }
    }
}

@Composable
fun MessOnboardingScreen(
    selectedRole: LoginRole,
    displayName: String,
    photoData: String,
    isBusy: Boolean,
    onCreateMess: (String) -> Unit,
    onJoinMess: (String) -> Unit,
    onSwitchToUserLogin: () -> Unit,
    onSignOut: () -> Unit
) {
    var messName by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NeutralCanvas)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CleanCard {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MemberAvatar(name = displayName, photoData = photoData, size = 50.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = if (selectedRole == LoginRole.MANAGER) "Manager Setup" else "Member Setup",
                            style = MaterialTheme.typography.bodySmall,
                            color = PrimaryCoral
                        )
                    }
                    OutlinedButton(onClick = onSignOut) {
                        Text("Sign Out")
                    }
                }
            }

            if (selectedRole == LoginRole.MANAGER) {
                CleanCard {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.RestaurantMenu, contentDescription = null, tint = PrimaryCoral)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Create a New Mess", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Start a shared cloud mess as this month's Manager. You will receive an invite code for roommates to join.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedTextField(
                            value = messName,
                            onValueChange = { messName = it },
                            label = { Text("Mess / Flat Name") },
                            placeholder = { Text("e.g., Green Villa Mess") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_mess_name_input")
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { onCreateMess(messName) },
                            enabled = !isBusy && messName.trim().length >= 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("create_mess_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SecondarySlate)
                        ) {
                            Text("Create Mess as Manager")
                        }
                    }
                }

                CleanCard(containerColor = SecondarySlateSoft) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Looking to join an existing mess?",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Switch to User Login to join an existing mess with a roommate's invite code.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(onClick = onSwitchToUserLogin) {
                            Text("Switch to User Login")
                        }
                    }
                }
            } else {
                CleanCard {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.GroupAdd, contentDescription = null, tint = PrimaryCoral)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Join Your Mess", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Enter the 6-character Invite Code from your Mess Manager. Your name and photo will appear on the Manager Dashboard immediately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedTextField(
                            value = inviteCode,
                            onValueChange = { inviteCode = it.uppercase().take(10) },
                            label = { Text("Mess Invite Code") },
                            placeholder = { Text("e.g., AB4K92") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("join_invite_code_input")
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { onJoinMess(inviteCode) },
                            enabled = !isBusy && inviteCode.trim().length >= 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("join_mess_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral)
                        ) {
                            Text("Join Mess")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoleAccessBlockedScreen(
    messName: String,
    activeManagerName: String,
    onSwitchToUserMode: () -> Unit,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NeutralCanvas)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        CleanCard(modifier = Modifier.widthIn(max = 460.dp)) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(DangerSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Manager access restricted",
                        tint = DangerCrimson,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Manager Login Restricted",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Only the active Mess Manager ($activeManagerName) for \"$messName\" can enter via Manager Login. All other members must use User Login unless Admin control is transferred to them.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onSwitchToUserMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("switch_to_user_login_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Continue in User Mode")
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Sign Out & Switch Gmail")
                }
            }
        }
    }
}
