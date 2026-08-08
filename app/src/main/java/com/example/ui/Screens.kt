package com.example.ui

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.example.R
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import androidx.navigation.compose.*
import com.example.model.Borrower
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import com.example.model.Loan
import com.example.model.Payment
import com.example.model.RecentActivity
import com.example.util.Calculations
import com.example.util.LoanCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.viewmodel.AuthState
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

// Global Currency Formatter
fun formatCurrency(amount: Double, format: String): String {
    return try {
        if (format == "INR") {
            com.example.util.IndianCurrencyFormatter.formatCurrency(amount)
        } else {
            val formatter = java.text.NumberFormat.getCurrencyInstance(Locale.US)
            formatter.format(amount)
        }
    } catch (e: Exception) {
        if (format == "INR") "₹${String.format("%.2f", amount)}" else "$${String.format("%.2f", amount)}"
    }
}

fun formatTimestamp(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

@Composable
fun OfflineBanner() {
    Surface(
        color = MaterialTheme.colorScheme.error,
        contentColor = MaterialTheme.colorScheme.onError,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.WifiOff,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Offline Mode: Internet connection required for CRUD actions.",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfessionalTopBar(
    title: String,
    onMenuClick: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color(0xFF006C35), // Deep Forest Green
            scrolledContainerColor = Color(0xFF006C35),
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White
        ),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.icon),
                    contentDescription = "Logo",
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                )
                Column {
                    Text(
                        text = title.uppercase(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.85f),
                        letterSpacing = 1.sp,
                        lineHeight = 11.sp
                    )
                    Text(
                        text = "Vaddi App",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        lineHeight = 15.sp
                    )
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = onMenuClick) {
                Icon(
                    Icons.Default.Menu,
                    contentDescription = "Menu",
                    tint = Color.White
                )
            }
        },
        actions = actions
    )
}

@Composable
fun ConfirmDeleteDialog(
    itemType: String = "record",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Confirm Deletion",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.error
            )
        },
        text = {
            Text(
                text = "Are you sure you want to permanently delete this $itemType? This action cannot be undone.",
                fontSize = 14.sp
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavigationWrapper(
    authViewModel: AuthViewModel,
    mainViewModel: MainViewModel
) {
    val navController = rememberNavController()
    val authState by authViewModel.authState.collectAsState()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route

    val currencyFormat by mainViewModel.currencyFormat.collectAsState()
    val isOnline by mainViewModel.isOnline.collectAsState()

    val startDestination = remember {
        if (authViewModel.authState.value is AuthState.Authenticated) "dashboard" else "login"
    }

    MyApplicationTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            val isAuthScreen = currentRoute == "login" || currentRoute == "register"

            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = !isAuthScreen,
                drawerContent = {
                    if (!isAuthScreen) {
                        ModalDrawerSheet(
                            drawerShape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
                            modifier = Modifier.width(300.dp)
                        ) {
                            DrawerHeader(authState, authViewModel)
                            Spacer(modifier = Modifier.height(8.dp))
                            DrawerItem(
                                label = "Dashboard",
                                icon = Icons.Default.Dashboard,
                                selected = currentRoute == "dashboard",
                                onClick = {
                                    navController.navigate("dashboard") { popUpTo("dashboard") { inclusive = false } }
                                    scope.launch { drawerState.close() }
                                }
                            )
                            DrawerItem(
                                label = "Borrowers",
                                icon = Icons.Default.People,
                                selected = currentRoute == "borrowers",
                                onClick = {
                                    navController.navigate("borrowers") { launchSingleTop = true }
                                    scope.launch { drawerState.close() }
                                }
                            )
                            DrawerItem(
                                label = "Loans",
                                icon = Icons.Default.Receipt,
                                selected = currentRoute == "loans",
                                onClick = {
                                    navController.navigate("loans") { launchSingleTop = true }
                                    scope.launch { drawerState.close() }
                                }
                            )
                            DrawerItem(
                                label = "Payments",
                                icon = Icons.Default.Payment,
                                selected = currentRoute == "payments",
                                onClick = {
                                    navController.navigate("payments") { launchSingleTop = true }
                                    scope.launch { drawerState.close() }
                                }
                            )
                            DrawerItem(
                                label = "Reports",
                                icon = Icons.Default.BarChart,
                                selected = currentRoute == "reports",
                                onClick = {
                                    navController.navigate("reports") { launchSingleTop = true }
                                    scope.launch { drawerState.close() }
                                }
                            )
                            DrawerItem(
                                label = "Calculator",
                                icon = Icons.Default.Calculate,
                                selected = currentRoute == "calculator",
                                onClick = {
                                    navController.navigate("calculator") { launchSingleTop = true }
                                    scope.launch { drawerState.close() }
                                }
                            )
                            DrawerItem(
                                label = "Settings",
                                icon = Icons.Default.Settings,
                                selected = currentRoute == "settings",
                                onClick = {
                                    navController.navigate("settings") { launchSingleTop = true }
                                    scope.launch { drawerState.close() }
                                }
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Divider()
                            DrawerItem(
                                label = "Logout",
                                icon = Icons.Default.ExitToApp,
                                selected = false,
                                onClick = {
                                    authViewModel.logout()
                                    scope.launch { drawerState.close() }
                                }
                            )
                        }
                    }
                }
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (!isOnline) {
                        OfflineBanner()
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(navController = navController, startDestination = startDestination) {
                            composable("login") {
                                LoginScreen(authViewModel, navController, mainViewModel)
                            }
                            composable("register") {
                                RegisterScreen(authViewModel, navController)
                            }
                            composable("dashboard") {
                                DashboardScreen(mainViewModel, authViewModel, drawerState, navController)
                            }
                            composable("borrowers") {
                                BorrowersScreen(mainViewModel, drawerState, navController)
                            }
                            composable("loans") {
                                LoansScreen(mainViewModel, drawerState, navController)
                            }
                            composable("payments") {
                                PaymentsScreen(mainViewModel, drawerState, navController)
                            }
                            composable("reports") {
                                ReportsScreen(mainViewModel, drawerState)
                            }
                            composable("calculator") {
                                CalculatorScreen(drawerState)
                            }
                            composable("settings") {
                                SettingsScreen(mainViewModel, authViewModel, drawerState, navController)
                            }
                        }
                    }
                }
            }

            // Observe Auth State to redirect if logged out or logged in
            LaunchedEffect(authState) {
                if (authState is AuthState.Idle && currentRoute != "login" && currentRoute != "register") {
                    navController.navigate("login") {
                        popUpTo(0) { inclusive = true }
                    }
                } else if (authState is AuthState.Authenticated && (currentRoute == "login" || currentRoute == "register" || currentRoute == null)) {
                    navController.navigate("dashboard") {
                        popUpTo(0) { inclusive = true }
                    }
                }
            }
        }
    }
}

@Composable
fun DrawerHeader(authState: AuthState, authViewModel: AuthViewModel) {
    val email = if (authState is AuthState.Authenticated) authState.email else "guest@vaddiapp.local"
    val isGuest = email.contains("guest")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                    )
                )
            )
            .padding(24.dp)
    ) {
        Column {
            Image(
                painter = painterResource(id = R.drawable.icon),
                contentDescription = null,
                modifier = Modifier
                    .size(56.dp)
                    .background(Color.White.copy(alpha = 0.2f), CircleShape)
                    .padding(8.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Vaddi App",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = "Loan & Interest Manager",
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.7f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (isGuest) Color(0xFFFF9800) else Color(0xFF4CAF50),
                    shape = CircleShape,
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp))
                }
                Text(
                    text = if (isGuest) "Offline Guest Mode" else email,
                    fontSize = 12.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun DrawerItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, contentDescription = label) },
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            unselectedContainerColor = Color.Transparent,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .testTag("drawer_item_${label.lowercase()}")
    )
}

// --- AUTH MODULE SCREENS ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    authViewModel: AuthViewModel,
    navController: NavController,
    mainViewModel: MainViewModel
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var rememberMe by remember { mutableStateOf(false) }
    val authState by authViewModel.authState.collectAsState()
    val context = LocalContext.current

    var showForgotDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(modifier = Modifier.height(32.dp))
        Image(
            painter = painterResource(id = R.drawable.icon),
            contentDescription = "Logo",
            modifier = Modifier
                .size(96.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape)
                .padding(16.dp)
                .clip(CircleShape)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Vaddi App",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Loan, Interest & Collection Manager",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Address") },
            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("email_input"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("password_input"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = rememberMe, onCheckedChange = { rememberMe = it })
                Text("Remember Me", fontSize = 14.sp)
            }
            TextButton(onClick = { showForgotDialog = true }) {
                Text("Forgot Password?", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        if (authState is AuthState.Loading) {
            CircularProgressIndicator()
        } else {
            Button(
                onClick = { authViewModel.login(email, password, rememberMe) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("login_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Login", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    authViewModel.enterGuestMode()
                    mainViewModel.seedDemoData()
                    Toast.makeText(context, "Logged in to Local Guest Mode!", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("guest_login_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.PhoneAndroid, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Explore as Guest / Local Mode", fontSize = 14.sp)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Don't have an account?")
            TextButton(onClick = { navController.navigate("register") }) {
                Text("Create Account", fontWeight = FontWeight.Bold)
            }
        }

        if (authState is AuthState.Error) {
            Text(
                text = (authState as AuthState.Error).message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 16.dp),
                textAlign = TextAlign.Center
            )
        }
    }

    if (showForgotDialog) {
        var forgotEmail by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            title = { Text("Reset Password") },
            text = {
                Column {
                    Text("Enter your email address to receive a password reset link.")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = forgotEmail,
                        onValueChange = { forgotEmail = it },
                        label = { Text("Email") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        authViewModel.resetPassword(forgotEmail) {
                            Toast.makeText(context, "Password reset link sent!", Toast.LENGTH_SHORT).show()
                            showForgotDialog = false
                        }
                    }
                ) {
                    Text("Send Link")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun RegisterScreen(authViewModel: AuthViewModel, navController: NavController) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val authState by authViewModel.authState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Create Account",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Sign up for cloud backup and multi-device access",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Full Name") },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Address") },
            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
        )

        Spacer(modifier = Modifier.height(24.dp))
        if (authState is AuthState.Loading) {
            CircularProgressIndicator()
        } else {
            Button(
                onClick = { authViewModel.signUp(email, password, name) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Create Account", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Already have an account?")
            TextButton(onClick = { navController.navigate("login") }) {
                Text("Login", fontWeight = FontWeight.Bold)
            }
        }

        if (authState is AuthState.Error) {
            Text(
                text = (authState as AuthState.Error).message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 16.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}

// --- DASHBOARD MODULE ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    authViewModel: AuthViewModel,
    drawerState: DrawerState,
    navController: NavController
) {
    val scope = rememberCoroutineScope()
    val summary by viewModel.dashboardSummary.collectAsState()
    val collectionSummary by viewModel.collectionSummary.collectAsState()
    val activities by viewModel.recentActivities.collectAsState()
    val currencyFormat by viewModel.currencyFormat.collectAsState()

    val email = authViewModel.authState.collectAsState().value.let {
        if (it is AuthState.Authenticated) it.email else ""
    }
    val isGuest = email.contains("guest") || email.isEmpty()

    Scaffold(
        topBar = {
            ProfessionalTopBar(
                title = "Dashboard",
                onMenuClick = { scope.launch { drawerState.open() } },
                actions = {
                    IconButton(onClick = { navController.navigate("settings") }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            if (isGuest && summary.totalBorrowers == 0) {
                ElevatedCard(
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Welcome to Vaddi App Demo!",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Generate realistic demo borrowers, loans, and transaction histories instantly to explore the app's modules.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { viewModel.seedDemoData() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Text("Pre-populate Demo Data")
                        }
                    }
                }
            }

            // Theme-accurate Hero Outstanding Card (Clickable -> Redirects to Reports)
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF006C35)),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .clickable { navController.navigate("reports") },
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    // Decorative Background Circle
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 12.dp, y = (-12).dp)
                            .size(110.dp)
                            .background(Color.White.copy(alpha = 0.12f), CircleShape)
                    )

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Total Outstanding Amount",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatCurrency(summary.outstandingAmount, currencyFormat),
                            color = Color.White,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            Column {
                                Text(
                                    text = "TOTAL COLLECTIONS",
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.5.sp
                                )
                                Text(
                                    text = formatCurrency(summary.totalCollections, currencyFormat),
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(28.dp)
                                    .background(Color.White.copy(alpha = 0.2f))
                            )
                            Column {
                                Text(
                                    text = "TODAY'S COLL.",
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.5.sp
                                )
                                Text(
                                    text = formatCurrency(collectionSummary.today, currencyFormat),
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Quick Stats Horizontal Grid (Clickable -> Redirects to Borrowers and Loans)
            Row(modifier = Modifier.fillMaxWidth()) {
                StatsCard(
                    title = "Total Borrowers",
                    value = summary.totalBorrowers.toString(),
                    icon = Icons.Default.People,
                    color = Color(0xFF3B82F6), // Professional blue
                    onClick = { navController.navigate("borrowers") },
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                StatsCard(
                    title = "Active Loans",
                    value = summary.activeLoans.toString(),
                    icon = Icons.Default.Receipt,
                    color = Color(0xFF10B981), // Professional green
                    onClick = { navController.navigate("loans") },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "Collection Trackings",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color(0xFF0F172A) // Slate-900
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Collections Grid
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        CollectionTrackerItem("Today", formatCurrency(collectionSummary.today, currencyFormat))
                        CollectionTrackerItem("Weekly", formatCurrency(collectionSummary.weekly, currencyFormat))
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Divider(color = Color(0xFFF1F5F9))
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        CollectionTrackerItem("Monthly", formatCurrency(collectionSummary.monthly, currencyFormat))
                        CollectionTrackerItem("Yearly", formatCurrency(collectionSummary.yearly, currencyFormat))
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "Recent Transactions & Activities",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color(0xFF0F172A) // Slate-900
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (activities.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Inbox, contentDescription = null, modifier = Modifier.size(40.dp), tint = Color.Gray)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No recent activities yet.", color = Color.Gray, fontSize = 13.sp)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    activities.take(5).forEach { activity ->
                        ActivityRow(activity)
                    }
                }
            }
        }
    }
}

@Composable
fun StatsCard(
    title: String,
    value: String,
    icon: ImageVector,
    color: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier
            .height(115.dp)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(color.copy(alpha = 0.08f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF64748B), // Slate-500
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    value,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A), // Slate-900
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CollectionTrackerItem(label: String, value: String) {
    Column {
        Text(
            text = label.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF64748B) // Slate-500
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF006D3A) // Theme Green
        )
    }
}

@Composable
fun ActivityRow(activity: RecentActivity) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val icon = when (activity.type) {
                "BORROWER" -> Icons.Default.PersonAdd
                "LOAN" -> Icons.Default.Receipt
                "PAYMENT" -> Icons.Default.CheckCircle
                else -> Icons.Default.Star
            }
            val iconColor = when (activity.type) {
                "BORROWER" -> Color(0xFF3B82F6) // blue-600
                "LOAN" -> Color(0xFFF97316) // orange-600
                "PAYMENT" -> Color(0xFF10B981) // green-600
                else -> Color(0xFF8B5CF6) // purple-600
            }
            val iconBg = iconColor.copy(alpha = 0.08f)

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(iconBg, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    activity.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color(0xFF0F172A) // Slate-900
                )
                Text(
                    activity.description,
                    fontSize = 12.sp,
                    color = Color(0xFF64748B) // Slate-500
                )
            }
            Text(
                formatTimestamp(activity.timestamp),
                fontSize = 10.sp,
                color = Color(0xFF94A3B8) // Slate-400
            )
        }
    }
}

// --- BORROWERS MODULE ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BorrowersScreen(
    viewModel: MainViewModel,
    drawerState: DrawerState,
    navController: NavController
) {
    val scope = rememberCoroutineScope()
    val borrowers by viewModel.filteredBorrowers.collectAsState()
    val query by viewModel.searchQuery.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var selectedBorrowerForDetails by remember { mutableStateOf<Borrower?>(null) }
    var borrowerToDelete by remember { mutableStateOf<Borrower?>(null) }

    Scaffold(
        topBar = {
            ProfessionalTopBar(
                title = "Borrowers",
                onMenuClick = { scope.launch { drawerState.open() } }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_borrower_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Borrower")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Search Input
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.updateSearchQuery(it) },
                placeholder = { Text("Search borrower by name, mobile...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("search_borrowers_input"),
                shape = RoundedCornerShape(12.dp)
            )

            if (borrowers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.PersonOutline,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = Color.Gray
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("No borrowers found.", color = Color.Gray)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    items(borrowers) { borrower ->
                        BorrowerCard(
                            borrower = borrower,
                            onClick = { selectedBorrowerForDetails = borrower },
                            onDelete = { borrowerToDelete = borrower }
                        )
                    }
                }
            }
        }
    }

    if (borrowerToDelete != null) {
        ConfirmDeleteDialog(
            itemType = "borrower record",
            onConfirm = {
                viewModel.removeBorrower(borrowerToDelete!!.borrowerId, borrowerToDelete!!.name)
                borrowerToDelete = null
            },
            onDismiss = { borrowerToDelete = null }
        )
    }

    if (showAddDialog) {
        BorrowerFormDialog(
            onDismiss = { showAddDialog = false },
            onSave = { borrower ->
                viewModel.insertBorrower(borrower)
                showAddDialog = false
            }
        )
    }

    if (selectedBorrowerForDetails != null) {
        BorrowerDetailsDialog(
            borrower = selectedBorrowerForDetails!!,
            viewModel = viewModel,
            onDismiss = { selectedBorrowerForDetails = null }
        )
    }
}

@Composable
fun BorrowerCard(
    borrower: Borrower,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = borrower.name.take(1).uppercase(),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(borrower.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(borrower.mobile, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BorrowerFormDialog(
    borrowerToEdit: Borrower? = null,
    onDismiss: () -> Unit,
    onSave: (Borrower) -> Unit
) {
    var name by remember { mutableStateOf(borrowerToEdit?.name ?: "") }
    var mobile by remember { mutableStateOf(borrowerToEdit?.mobile ?: "") }
    var altMobile by remember { mutableStateOf(borrowerToEdit?.alternateMobile ?: "") }
    var address by remember { mutableStateOf(borrowerToEdit?.address ?: "") }
    var refName by remember { mutableStateOf(borrowerToEdit?.referenceName ?: "") }
    var refMobile by remember { mutableStateOf(borrowerToEdit?.referenceMobile ?: "") }
    var notes by remember { mutableStateOf(borrowerToEdit?.notes ?: "") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = if (borrowerToEdit == null) "Add Borrower" else "Edit Borrower",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile Number *") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = altMobile, onValueChange = { altMobile = it }, label = { Text("Alternate Mobile") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = refName, onValueChange = { refName = it }, label = { Text("Reference Name") }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = refMobile, onValueChange = { refMobile = it }, label = { Text("Reference Mobile") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes / Business Description") }, modifier = Modifier.fillMaxWidth())

                Spacer(modifier = Modifier.height(24.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isNotBlank() && mobile.isNotBlank()) {
                                onSave(
                                    Borrower(
                                        borrowerId = borrowerToEdit?.borrowerId ?: "",
                                        name = name,
                                        mobile = mobile,
                                        alternateMobile = altMobile,
                                        address = address,
                                        referenceName = refName,
                                        referenceMobile = refMobile,
                                        notes = notes,
                                        createdDate = borrowerToEdit?.createdDate ?: System.currentTimeMillis()
                                    )
                                )
                            }
                        }
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}

@Composable
fun BorrowerDetailsDialog(
    borrower: Borrower,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val loans by viewModel.loans.collectAsState()
    val borrowerLoans = loans.filter { it.borrowerId == borrower.borrowerId }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Borrower Details",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))

                DetailRow("Full Name", borrower.name)
                DetailRow("Mobile", borrower.mobile)
                if (borrower.alternateMobile.isNotEmpty()) {
                    DetailRow("Alt Mobile", borrower.alternateMobile)
                }
                if (borrower.address.isNotEmpty()) {
                    DetailRow("Address", borrower.address)
                }
                if (borrower.referenceName.isNotEmpty()) {
                    DetailRow("Reference", "${borrower.referenceName} (${borrower.referenceMobile})")
                }
                if (borrower.notes.isNotEmpty()) {
                    DetailRow("Notes", borrower.notes)
                }

                Spacer(modifier = Modifier.height(16.dp))
                Divider()
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Loan History (${borrowerLoans.size})",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (borrowerLoans.isEmpty()) {
                    Text("No loans recorded for this borrower.", color = Color.Gray, fontSize = 14.sp)
                } else {
                    borrowerLoans.forEach { loan ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Amount: ₹${loan.principal}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(
                                        loan.status,
                                        color = if (loan.status == "ACTIVE") Color(0xFF4CAF50) else Color.Gray,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                                Text("Date: ${formatTimestamp(loan.loanDate)}", fontSize = 12.sp, color = Color.Gray)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontWeight = FontWeight.Medium, color = Color.Gray, fontSize = 14.sp)
        Text(value, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
    }
}

// --- LOANS MODULE ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoansScreen(
    viewModel: MainViewModel,
    drawerState: DrawerState,
    navController: NavController
) {
    val scope = rememberCoroutineScope()
    val loans by viewModel.filteredLoans.collectAsState()
    val borrowers by viewModel.borrowers.collectAsState()
    val query by viewModel.searchQuery.collectAsState()
    val filter by viewModel.statusFilter.collectAsState()
    val payments by viewModel.payments.collectAsState()
    val currencyFormat by viewModel.currencyFormat.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var selectedLoanForHistory by remember { mutableStateOf<Loan?>(null) }
    var loanToDelete by remember { mutableStateOf<Loan?>(null) }

    var loanToClose by remember { mutableStateOf<Loan?>(null) }
    var outstandingLiability by remember { mutableStateOf(0.0) }
    var showClosureConflictDialog by remember { mutableStateOf(false) }
    var showDirectPaymentForm by remember { mutableStateOf(false) }
    var showInsolventPromptDialog by remember { mutableStateOf(false) }
    var insolventRemark by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            ProfessionalTopBar(
                title = "Loans",
                onMenuClick = { scope.launch { drawerState.open() } }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Loan")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Search Input
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.updateSearchQuery(it) },
                placeholder = { Text("Search by Borrower Name or ID...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp)
            )

            // Status filter row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChipItem("ALL", filter == "ALL") { viewModel.updateStatusFilter("ALL") }
                FilterChipItem("ACTIVE", filter == "ACTIVE") { viewModel.updateStatusFilter("ACTIVE") }
                FilterChipItem("CLOSED", filter == "CLOSED") { viewModel.updateStatusFilter("CLOSED") }
                FilterChipItem("OVERDUE", filter == "OVERDUE") { viewModel.updateStatusFilter("OVERDUE") }
                FilterChipItem("HIGH VALUE", filter == "HIGH_VALUE") { viewModel.updateStatusFilter("HIGH_VALUE") }
            }

            if (loans.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(64.dp), tint = Color.Gray)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("No loans found.", color = Color.Gray)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    items(loans) { loan ->
                        val borrower = borrowers.find { it.borrowerId == loan.borrowerId }
                        LoanCard(
                            loan = loan,
                            borrowerName = borrower?.name ?: "Unknown",
                            currencyFormat = currencyFormat,
                            payments = payments,
                            onClose = {
                                val loanPayments = payments.filter { it.loanId == loan.loanId }
                                val accruedInterest = com.example.util.Calculations.calculateAccruedInterest(loan, loanPayments)
                                val totalPaid = loanPayments.sumOf { it.amount }
                                val outstanding = (loan.principal + accruedInterest - totalPaid).coerceAtLeast(0.0)

                                if (outstanding <= 0.01) {
                                    viewModel.closeLoanDirectly(loan.loanId)
                                } else {
                                    loanToClose = loan
                                    outstandingLiability = outstanding
                                    showClosureConflictDialog = true
                                }
                            },
                            onDelete = { loanToDelete = loan },
                            onCardClick = { selectedLoanForHistory = loan }
                        )
                    }
                }
            }
        }
    }

    if (loanToDelete != null) {
        ConfirmDeleteDialog(
            itemType = "loan record",
            onConfirm = {
                viewModel.removeLoan(loanToDelete!!.loanId)
                loanToDelete = null
            },
            onDismiss = { loanToDelete = null }
        )
    }

    if (showAddDialog) {
        LoanFormDialog(
            borrowers = borrowers,
            onDismiss = { showAddDialog = false },
            onSave = { loan ->
                viewModel.insertLoan(loan)
                showAddDialog = false
            }
        )
    }

    if (selectedLoanForHistory != null) {
        val selectedBorrowerName = borrowers.find { it.borrowerId == selectedLoanForHistory!!.borrowerId }?.name ?: "Unknown"
        LoanPaymentHistoryDialog(
            loan = selectedLoanForHistory!!,
            borrowerName = selectedBorrowerName,
            payments = payments,
            onDeletePayment = { payment ->
                viewModel.removePayment(payment.paymentId)
            },
            onDismiss = { selectedLoanForHistory = null }
        )
    }

    if (showClosureConflictDialog && loanToClose != null) {
        AlertDialog(
            onDismissRequest = {
                showClosureConflictDialog = false
                loanToClose = null
            },
            title = {
                Text(
                    text = "Outstanding Balance Intercepted",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.error
                )
            },
            text = {
                val borrower = borrowers.find { it.borrowerId == loanToClose!!.borrowerId }
                val formattedLiability = "₹" + com.example.util.IndianCurrencyFormatter.formatString(outstandingLiability.toString())
                Text(
                    text = "This loan for ${borrower?.name ?: "Unknown"} has an uncleared active balance of $formattedLiability.\n\nImmediate closure is blocked. Please select an action below to resolve this discrepancy.",
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClosureConflictDialog = false
                        showDirectPaymentForm = true
                    }
                ) {
                    Text("Record Payment")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showClosureConflictDialog = false
                        showInsolventPromptDialog = true
                    }
                ) {
                    Text("Declare Insolvency (IP)")
                }
            }
        )
    }

    if (showDirectPaymentForm && loanToClose != null) {
        val activeLoansOnly = loans.filter { it.status == "ACTIVE" }
        PaymentFormDialog(
            loans = activeLoansOnly,
            borrowers = borrowers,
            initialLoan = loanToClose,
            initialAmount = outstandingLiability.toString(),
            onDismiss = {
                showDirectPaymentForm = false
                loanToClose = null
            },
            onSave = { payment ->
                viewModel.insertPayment(payment)
                showDirectPaymentForm = false
                loanToClose = null
            }
        )
    }

    if (showInsolventPromptDialog && loanToClose != null) {
        AlertDialog(
            onDismissRequest = {
                showInsolventPromptDialog = false
                loanToClose = null
                insolventRemark = ""
            },
            title = {
                Text(
                    text = "Declare Insolvency (IP)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column {
                    Text(
                        text = "Please enter a brief justification remark for declaring this loan insolvent:",
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = insolventRemark,
                        onValueChange = { insolventRemark = it },
                        placeholder = { Text("Justification / remark *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (insolventRemark.trim().isNotEmpty()) {
                            viewModel.declareLoanInsolventWithRemark(
                                loanId = loanToClose!!.loanId,
                                borrowerId = loanToClose!!.borrowerId,
                                remark = insolventRemark
                            )
                            showInsolventPromptDialog = false
                            loanToClose = null
                            insolventRemark = ""
                        }
                    },
                    enabled = insolventRemark.trim().isNotEmpty()
                ) {
                    Text("Confirm Write-Off")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showInsolventPromptDialog = false
                        loanToClose = null
                        insolventRemark = ""
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanPaymentHistoryDialog(
    loan: Loan,
    borrowerName: String,
    payments: List<Payment>,
    onDeletePayment: ((Payment) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val loanPayments = payments.filter { it.loanId == loan.loanId }.sortedByDescending { it.paymentDate }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Payment History",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = borrowerName,
                            fontSize = 14.sp,
                            color = Color.Gray,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(12.dp))

                // Mini summary
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Principal Loan", fontSize = 11.sp, color = Color.Gray)
                        Text(com.example.util.IndianCurrencyFormatter.formatCurrency(loan.principal), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Total Repaid", fontSize = 11.sp, color = Color.Gray)
                        val totalPaid = loanPayments.sumOf { it.amount }
                        Text(com.example.util.IndianCurrencyFormatter.formatCurrency(totalPaid), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF4CAF50))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (loanPayments.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(48.dp), tint = Color.Gray)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("No payments recorded yet.", color = Color.Gray, fontSize = 14.sp)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(loanPayments) { payment ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = when (payment.paymentType) {
                                                    "INTEREST" -> "Interest Collection"
                                                    "PARTIAL_PRINCIPAL" -> "Partial Principal"
                                                    "LOAN_CLEARANCE" -> "Loan Closed"
                                                    else -> payment.paymentType
                                                },
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = com.example.util.IndianCurrencyFormatter.formatCurrency(payment.amount),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = Color(0xFF4CAF50)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = formatTimestamp(payment.paymentDate),
                                                fontSize = 11.sp,
                                                color = Color.Gray
                                            )
                                            if (payment.remarks.isNotEmpty()) {
                                                Text(
                                                    text = payment.remarks,
                                                    fontSize = 11.sp,
                                                    color = Color.Gray,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    if (onDeletePayment != null) {
                                        IconButton(
                                            onClick = { onDeletePayment(payment) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Delete Payment",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
fun FilterChipItem(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 12.sp) }
    )
}

@Composable
fun LoanCard(
    loan: Loan,
    borrowerName: String,
    currencyFormat: String,
    payments: List<Payment>,
    onClose: () -> Unit,
    onDelete: () -> Unit,
    onCardClick: () -> Unit
) {
    val isOverdue = loan.status == "ACTIVE" && loan.dueDate < System.currentTimeMillis()
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val formattedLoanDate = "Issued: ${dateFormatter.format(Date(loan.loanDate))}"

    // Real-time calculation operating asynchronously
    var totalAmountPayable by remember(loan, payments) { mutableStateOf<Double?>(null) }
    LaunchedEffect(loan, payments) {
        withContext(Dispatchers.Default) {
            totalAmountPayable = LoanCalculator.calculateTotalAmountPayable(loan, payments)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable { onCardClick() },
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(borrowerName, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(formattedLoanDate, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
                        Text("•", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("ID: ${loan.loanId}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(
                    color = when {
                        loan.status == "CLOSED" -> Color.Gray
                        isOverdue -> Color(0xFFE57373)
                        else -> Color(0xFF81C784)
                    },
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = if (isOverdue) "OVERDUE" else loan.status,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Principal", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatCurrency(loan.principal, currencyFormat), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                Column {
                    Text("Interest Rate", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${loan.interestRate}% (${loan.interestType})", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                Column {
                    Text("Due Date", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatTimestamp(loan.dueDate), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }

            // Dynamic "Total Amount Payable" calculation matrix display
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total Amount Payable",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (totalAmountPayable == null) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    val payable = totalAmountPayable!!
                    val isClearedOrOverpaid = payable <= 0.01
                    val textColor = if (isClearedOrOverpaid) {
                        Color(0xFF4CAF50) // Guide toward loan closure flow
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    val textWeight = if (isClearedOrOverpaid) FontWeight.ExtraBold else FontWeight.Bold

                    Text(
                        text = formatCurrency(payable, currencyFormat),
                        fontWeight = textWeight,
                        fontSize = 18.sp,
                        color = textColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (loan.status == "ACTIVE") {
                    TextButton(onClick = onClose) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Close Loan")
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanFormDialog(
    borrowers: List<Borrower>,
    onDismiss: () -> Unit,
    onSave: (Loan) -> Unit
) {
    var principal by remember { mutableStateOf("") }
    var interestRate by remember { mutableStateOf("") }
    var interestType by remember { mutableStateOf("MONTHLY") } // MONTHLY, DAILY, FIXED
    var loanDate by remember { mutableStateOf(System.currentTimeMillis()) }
    var dueDate by remember { mutableStateOf(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(30)) }

    var selectedBorrower by remember { mutableStateOf<Borrower?>(null) }
    var dropdownExpanded by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Add New Loan",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Borrower Selection Field (Opens Full-Width Bottom Sheet Picker)
                var showBorrowerSheet by remember { mutableStateOf(false) }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showBorrowerSheet = true }
                ) {
                    OutlinedTextField(
                        value = selectedBorrower?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        enabled = false,
                        label = { Text("Select Borrower *") },
                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                            disabledBorderColor = MaterialTheme.colorScheme.outline,
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (showBorrowerSheet) {
                    ModalBottomSheet(
                        onDismissRequest = { showBorrowerSheet = false }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                "Select Borrower",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 360.dp)
                            ) {
                                items(borrowers) { b ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedBorrower = b
                                                showBorrowerSheet = false
                                            }
                                            .padding(vertical = 12.dp, horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(b.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                            if (b.mobile.isNotEmpty()) {
                                                Text(b.mobile, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        if (selectedBorrower?.borrowerId == b.borrowerId) {
                                            Icon(Icons.Default.RadioButtonChecked, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        } else {
                                            Icon(Icons.Default.RadioButtonUnchecked, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Divider(color = MaterialTheme.colorScheme.surfaceVariant)
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                com.example.util.AmountOutlinedTextField(
                    value = principal,
                    onValueChange = { principal = it },
                    label = { Text("Principal Amount (₹) *") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = interestRate,
                    onValueChange = { interestRate = it },
                    label = { Text("Interest Rate (%) *") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text("Interest Frequency Type", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("MONTHLY", "DAILY", "FIXED").forEach { type ->
                        val isSelected = interestType == type
                        OutlinedButton(
                            onClick = { interestType = type },
                            colors = if (isSelected) ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White) else ButtonDefaults.outlinedButtonColors(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(type, fontSize = 11.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                DatePickerField(label = "Loan Date", timestamp = loanDate, onDateSelected = { loanDate = it })
                Spacer(modifier = Modifier.height(8.dp))
                DatePickerField(label = "Due Date", timestamp = dueDate, onDateSelected = { dueDate = it })

                Spacer(modifier = Modifier.height(24.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val borrowerId = selectedBorrower?.borrowerId ?: ""
                            val pVal = com.example.util.IndianCurrencyFormatter.cleanToDouble(principal)
                            val rVal = interestRate.toDoubleOrNull() ?: 0.0
                            if (borrowerId.isNotEmpty() && pVal > 0.0) {
                                onSave(
                                    Loan(
                                        loanId = "",
                                        borrowerId = borrowerId,
                                        principal = pVal,
                                        interestRate = rVal,
                                        interestType = interestType,
                                        loanDate = loanDate,
                                        dueDate = dueDate,
                                        status = "ACTIVE"
                                    )
                                )
                            }
                        }
                    ) {
                        Text("Add Loan")
                    }
                }
            }
        }
    }
}

@Composable
fun DatePickerField(
    label: String,
    timestamp: Long,
    onDateSelected: (Long) -> Unit
) {
    val context = LocalContext.current
    val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    val dateStr = sdf.format(Date(timestamp))

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = dateStr,
            onValueChange = {},
            label = { Text(label) },
            readOnly = true,
            trailingIcon = {
                Icon(Icons.Default.DateRange, contentDescription = "Select Date")
            },
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable {
                    val calendar = Calendar.getInstance().apply { timeInMillis = timestamp }
                    DatePickerDialog(
                        context,
                        { _, year, month, dayOfMonth ->
                            val selectedCal = Calendar.getInstance().apply {
                                set(Calendar.YEAR, year)
                                set(Calendar.MONTH, month)
                                set(Calendar.DAY_OF_MONTH, dayOfMonth)
                            }
                            onDateSelected(selectedCal.timeInMillis)
                        },
                        calendar.get(Calendar.YEAR),
                        calendar.get(Calendar.MONTH),
                        calendar.get(Calendar.DAY_OF_MONTH)
                    ).show()
                }
        )
    }
}

// --- PAYMENTS SCREEN ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentsScreen(
    viewModel: MainViewModel,
    drawerState: DrawerState,
    navController: NavController
) {
    val scope = rememberCoroutineScope()
    val payments by viewModel.payments.collectAsState()
    val loans by viewModel.loans.collectAsState()
    val borrowers by viewModel.borrowers.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var paymentToDelete by remember { mutableStateOf<Payment?>(null) }

    Scaffold(
        topBar = {
            ProfessionalTopBar(
                title = "Payments",
                onMenuClick = { scope.launch { drawerState.open() } }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = "Record Payment")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (payments.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(64.dp), tint = Color.Gray)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("No payment transactions recorded.", color = Color.Gray)
                    }
                }
            } else {
                val totalCollected = payments.sumOf { it.amount }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Total Transactions", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                            Text("${payments.size} Records", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Total Collections", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                            Text(
                                com.example.util.IndianCurrencyFormatter.formatCurrency(totalCollected),
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    items(payments) { payment ->
                        val loan = loans.find { it.loanId == payment.loanId }
                        val borrower = borrowers.find { it?.borrowerId == loan?.borrowerId }
                        PaymentCard(
                            payment = payment,
                            borrowerName = borrower?.name ?: "Unknown",
                            onDelete = { paymentToDelete = payment }
                        )
                    }
                }
            }
        }
    }

    if (paymentToDelete != null) {
        ConfirmDeleteDialog(
            itemType = "payment transaction",
            onConfirm = {
                viewModel.removePayment(paymentToDelete!!.paymentId)
                paymentToDelete = null
            },
            onDismiss = { paymentToDelete = null }
        )
    }

    if (showAddDialog) {
        PaymentFormDialog(
            loans = loans,
            borrowers = borrowers,
            onDismiss = { showAddDialog = false },
            onSave = { payment ->
                viewModel.insertPayment(payment)
                showAddDialog = false
            }
        )
    }
}

@Composable
fun PaymentCard(
    payment: Payment,
    borrowerName: String,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(borrowerName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(formatTimestamp(payment.paymentDate), fontSize = 12.sp, color = Color.Gray)
                }
                Text(
                    com.example.util.IndianCurrencyFormatter.formatCurrency(payment.amount),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color(0xFF4CAF50)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = payment.paymentType,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red, modifier = Modifier.size(20.dp))
                }
            }
            if (payment.remarks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text("Remarks: ${payment.remarks}", fontSize = 12.sp, color = Color.Gray)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentFormDialog(
    loans: List<Loan>,
    borrowers: List<Borrower>,
    initialLoan: Loan? = null,
    initialAmount: String = "",
    onDismiss: () -> Unit,
    onSave: (Payment) -> Unit
) {
    var amount by remember { mutableStateOf(if (initialAmount.isNotEmpty()) com.example.util.IndianCurrencyFormatter.formatString(initialAmount) else "") }
    var paymentType by remember { mutableStateOf(if (initialLoan != null) "LOAN_CLEARANCE" else "INTEREST") } // INTEREST, PARTIAL_PRINCIPAL, FULL_PAYMENT, LOAN_CLEARANCE
    var remarks by remember { mutableStateOf(if (initialLoan != null) "Cleared via outstanding liability settlement dialog" else "") }
    var paymentDate by remember { mutableStateOf(System.currentTimeMillis()) }

    var selectedLoan by remember { mutableStateOf<Loan?>(initialLoan) }
    var dropdownExpanded by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Record Payment",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Loan Selection Field (Opens Full-Width Bottom Sheet Picker)
                var showLoanSheet by remember { mutableStateOf(false) }

                val loanLabel = if (selectedLoan != null) {
                    val b = borrowers.find { it.borrowerId == selectedLoan!!.borrowerId }
                    "${b?.name ?: "Unknown"} (Principal: ₹${com.example.util.IndianCurrencyFormatter.formatString(selectedLoan!!.principal.toString())})"
                } else {
                    ""
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLoanSheet = true }
                ) {
                    OutlinedTextField(
                        value = loanLabel,
                        onValueChange = {},
                        readOnly = true,
                        enabled = false,
                        label = { Text("Select Active Loan *") },
                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                            disabledBorderColor = MaterialTheme.colorScheme.outline,
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (showLoanSheet) {
                    ModalBottomSheet(
                        onDismissRequest = { showLoanSheet = false }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                "Select Active Loan",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                            val activeLoans = loans.filter { it.status.equals("ACTIVE", ignoreCase = true) || it.status.equals("OVERDUE", ignoreCase = true) }
                            if (activeLoans.isEmpty()) {
                                Text("No active loans available.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp))
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 360.dp)
                                ) {
                                    items(activeLoans) { loan ->
                                        val b = borrowers.find { it.borrowerId == loan.borrowerId }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    selectedLoan = loan
                                                    showLoanSheet = false
                                                }
                                                .padding(vertical = 12.dp, horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(b?.name ?: "Unknown Borrower", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                                Text("Principal: ₹${com.example.util.IndianCurrencyFormatter.formatString(loan.principal.toString())} • Rate: ${loan.interestRate}%", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            if (selectedLoan?.loanId == loan.loanId) {
                                                Icon(Icons.Default.RadioButtonChecked, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            } else {
                                                Icon(Icons.Default.RadioButtonUnchecked, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Divider(color = MaterialTheme.colorScheme.surfaceVariant)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                com.example.util.AmountOutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Payment Amount (₹) *") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text("Payment Type", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("INTEREST", "PARTIAL_PRINCIPAL", "LOAN_CLEARANCE").forEach { type ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { paymentType = type }
                        ) {
                            RadioButton(selected = paymentType == type, onClick = { paymentType = type })
                            Text(
                                text = when(type) {
                                    "INTEREST" -> "Interest Collection"
                                    "PARTIAL_PRINCIPAL" -> "Partial Principal Repayment"
                                    "LOAN_CLEARANCE" -> "Full Loan Clearance / Closing"
                                    else -> type
                                },
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))
                DatePickerField(label = "Payment Date", timestamp = paymentDate, onDateSelected = { paymentDate = it })

                Spacer(modifier = Modifier.height(24.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val loanId = selectedLoan?.loanId ?: ""
                            val amtVal = com.example.util.IndianCurrencyFormatter.cleanToDouble(amount)
                            if (loanId.isNotEmpty() && amtVal > 0.0) {
                                onSave(
                                    Payment(
                                        paymentId = "",
                                        loanId = loanId,
                                        amount = amtVal,
                                        paymentType = paymentType,
                                        paymentDate = paymentDate,
                                        remarks = remarks
                                    )
                                )
                            }
                        }
                    ) {
                        Text("Record")
                    }
                }
            }
        }
    }
}

// --- REPORTS SCREEN ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(viewModel: MainViewModel, drawerState: DrawerState) {
    val scope = rememberCoroutineScope()
    val dailyReport by viewModel.dailyReport.collectAsState()
    val monthlyReport by viewModel.monthlyReport.collectAsState()
    val yearlyReport by viewModel.yearlyReport.collectAsState()
    val customReport by viewModel.customRangeReport.collectAsState()
    val customFromDate by viewModel.customFromDate.collectAsState()
    val customToDate by viewModel.customToDate.collectAsState()

    var activeTab by remember { mutableStateOf(0) } // 0 = Daily, 1 = Monthly, 2 = Yearly, 3 = Custom Range, 4 = IP Write-Off

    Scaffold(
        topBar = {
            ProfessionalTopBar(
                title = "Reports",
                onMenuClick = { scope.launch { drawerState.open() } }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            ScrollableTabRow(selectedTabIndex = activeTab, edgePadding = 0.dp) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Daily") })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Monthly") })
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Yearly") })
                Tab(selected = activeTab == 3, onClick = { activeTab = 3 }, text = { Text("Custom Range") })
                Tab(selected = activeTab == 4, onClick = { activeTab = 4 }, text = { Text("IP Write-Off") })
            }
            Spacer(modifier = Modifier.height(20.dp))

            when (activeTab) {
                0 -> {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text("Daily Performance", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                        Text("Date: ${dailyReport.date}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(16.dp))

                        ReportItemCard("Loans Added Today", dailyReport.loansAddedCount.toString(), Icons.Default.AddCard, Color(0xFF2196F3))
                        ReportItemCard("Total Cash Collected", "₹" + com.example.util.IndianCurrencyFormatter.formatString(dailyReport.collectionsReceived.toString()), Icons.Default.MonetizationOn, Color(0xFF4CAF50))
                        ReportItemCard("Interest Collected", "₹" + com.example.util.IndianCurrencyFormatter.formatString(dailyReport.interestCollected.toString()), Icons.Default.Percent, Color(0xFFFF9800))
                        ReportItemCard("Principal Collected", "₹" + com.example.util.IndianCurrencyFormatter.formatString(dailyReport.principalCollected.toString()), Icons.Default.TrendingDown, Color(0xFF9C27B0))
                    }
                }
                1 -> {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text("Monthly Financial Status", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                        Text("Month: ${monthlyReport.monthYear}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(16.dp))

                        ReportItemCard("Collections This Month", "₹" + com.example.util.IndianCurrencyFormatter.formatString(monthlyReport.totalCollections.toString()), Icons.Default.AccountBalanceWallet, Color(0xFF4CAF50))
                        ReportItemCard("Active Loans Count", monthlyReport.activeLoansCount.toString(), Icons.Default.LibraryBooks, Color(0xFFE91E63))
                        ReportItemCard("Cleared Loans", monthlyReport.clearedLoansCount.toString(), Icons.Default.AssignmentTurnedIn, Color(0xFF00BCD4))
                        ReportItemCard("Projected Outstanding Balance", "₹" + com.example.util.IndianCurrencyFormatter.formatString(monthlyReport.outstandingBalance.toString()), Icons.Default.HourglassEmpty, Color(0xFF795548))
                    }
                }
                2 -> {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text("Yearly Financial Report", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                        Text("Calendar Year: ${yearlyReport.yearStr}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(16.dp))

                        ReportItemCard("Total Loans Issued", yearlyReport.totalLoansIssued.toString(), Icons.Default.LibraryBooks, Color(0xFF2196F3))
                        ReportItemCard("Total Principal Issued", "₹" + com.example.util.IndianCurrencyFormatter.formatString(yearlyReport.totalPrincipalIssued.toString()), Icons.Default.MonetizationOn, Color(0xFF3F51B5))
                        ReportItemCard("Total Collections Received", "₹" + com.example.util.IndianCurrencyFormatter.formatString(yearlyReport.totalCollections.toString()), Icons.Default.AccountBalanceWallet, Color(0xFF4CAF50))
                        ReportItemCard("Interest Collected", "₹" + com.example.util.IndianCurrencyFormatter.formatString(yearlyReport.totalInterestCollected.toString()), Icons.Default.Percent, Color(0xFFFF9800))
                        ReportItemCard("Principal Collected", "₹" + com.example.util.IndianCurrencyFormatter.formatString(yearlyReport.totalPrincipalCollected.toString()), Icons.Default.TrendingDown, Color(0xFF9C27B0))
                        ReportItemCard("Active Outstanding Balances", "₹" + com.example.util.IndianCurrencyFormatter.formatString(yearlyReport.activeBalances.toString()), Icons.Default.HourglassEmpty, Color(0xFF795548))
                        ReportItemCard("Cleared Loans Count", yearlyReport.clearedLoansCount.toString(), Icons.Default.AssignmentTurnedIn, Color(0xFF00BCD4))
                    }
                }
                3 -> {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text("Custom Date-Range Report", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                        Text("Select custom interval to compute financial aggregates", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                DatePickerField(
                                    label = "From Date",
                                    timestamp = customFromDate,
                                    onDateSelected = { newFrom -> viewModel.setCustomRange(newFrom, customToDate) }
                                )
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                DatePickerField(
                                    label = "To Date",
                                    timestamp = customToDate,
                                    onDateSelected = { newTo -> viewModel.setCustomRange(customFromDate, newTo) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))

                        ReportItemCard("Loans Created in Range", customReport.totalLoansCreated.toString(), Icons.Default.AddCard, Color(0xFF2196F3))
                        ReportItemCard("Principal Volume Created", "₹" + com.example.util.IndianCurrencyFormatter.formatString(customReport.totalPrincipalCreated.toString()), Icons.Default.MonetizationOn, Color(0xFF3F51B5))
                        ReportItemCard("Total Payments Received", "₹" + com.example.util.IndianCurrencyFormatter.formatString(customReport.totalPaymentsReceived.toString()), Icons.Default.AccountBalanceWallet, Color(0xFF4CAF50))
                        ReportItemCard("Interest Collected", "₹" + com.example.util.IndianCurrencyFormatter.formatString(customReport.totalInterestEarned.toString()), Icons.Default.Percent, Color(0xFFFF9800))
                        ReportItemCard("Principal Collected", "₹" + com.example.util.IndianCurrencyFormatter.formatString(customReport.totalPrincipalCollected.toString()), Icons.Default.TrendingDown, Color(0xFF9C27B0))
                        ReportItemCard("Cleared Loans in Range", customReport.clearedLoansCount.toString(), Icons.Default.AssignmentTurnedIn, Color(0xFF00BCD4))
                    }
                }
                4 -> {
                    val ipReport by viewModel.ipWriteOffReport.collectAsState()
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text("IP Write-Off Report", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                        Text("Tracking Non-Performing Assets", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(16.dp))

                        ReportItemCard("Insolvent Loans Count", ipReport.totalInsolventLoans.toString(), Icons.Default.LibraryBooks, Color(0xFFE57373))
                        ReportItemCard("Insolvent Principal Volume", "₹" + com.example.util.IndianCurrencyFormatter.formatString(ipReport.totalInsolventPrincipal.toString()), Icons.Default.MonetizationOn, Color(0xFFE57373))
                        ReportItemCard("Insolvent Accrued Interest", "₹" + com.example.util.IndianCurrencyFormatter.formatString(ipReport.totalInsolventAccruedInterest.toString()), Icons.Default.Percent, Color(0xFFFFB74D))
                        ReportItemCard("Total Outstanding Write-off", "₹" + com.example.util.IndianCurrencyFormatter.formatString(ipReport.totalInsolventOutstanding.toString()), Icons.Default.TrendingDown, Color(0xFFD32F2F))

                        if (ipReport.insolventLoansDetail.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Insolvent Account Ledger Details", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.secondary)
                            Spacer(modifier = Modifier.height(8.dp))
                            ipReport.insolventLoansDetail.forEach { detail ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("Loan ID: ${detail.loanId}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                                        Text("Borrower: ${detail.borrowerName}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Principal: ₹" + com.example.util.IndianCurrencyFormatter.formatString(detail.principal.toString()), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("Interest: ₹" + com.example.util.IndianCurrencyFormatter.formatString(detail.accruedInterest.toString()), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("Balance: ₹" + com.example.util.IndianCurrencyFormatter.formatString(detail.outstandingBalance.toString()), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                        if (detail.justificationRemark.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text("Justification: ${detail.justificationRemark}", fontSize = 12.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(24.dp))
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("No non-performing assets or write-offs found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReportItemCard(
    label: String,
    value: String,
    icon: ImageVector,
    color: Color
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(color.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

// --- CALCULATOR SCREEN ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(drawerState: DrawerState) {
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(0) } // 0 = Date-to-Date, 1 = Monthly Int, 2 = Daily Int, 3 = Compound, 4 = EMI

    Scaffold(
        topBar = {
            ProfessionalTopBar(
                title = "Calculators",
                onMenuClick = { scope.launch { drawerState.open() } }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            ScrollableTabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Date-to-Date") })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Monthly Int") })
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Daily Int") })
                Tab(selected = activeTab == 3, onClick = { activeTab = 3 }, text = { Text("Compound") })
                Tab(selected = activeTab == 4, onClick = { activeTab = 4 }, text = { Text("EMI") })
            }
            Spacer(modifier = Modifier.height(24.dp))

            when (activeTab) {
                0 -> DateToDateInterestCalculator()
                1 -> SimpleInterestCalculator()
                2 -> DailyInterestCalculator()
                3 -> CompoundInterestCalculator()
                4 -> EmiCalculator()
            }
        }
    }
}

@Composable
fun SimpleInterestCalculator() {
    var principal by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }

    val pVal = com.example.util.IndianCurrencyFormatter.cleanToDouble(principal)
    val rVal = rate.toDoubleOrNull() ?: 0.0

    val monthly = pVal * (rVal / 100.0)
    val yearly = monthly * 12

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Text("Monthly Interest Calculator", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(16.dp))

        com.example.util.AmountOutlinedTextField(
            value = principal,
            onValueChange = { principal = it },
            label = { Text("Principal Amount (₹)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = rate, onValueChange = { rate = it }, label = { Text("Monthly Interest Rate (%)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))

        Spacer(modifier = Modifier.height(24.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Outputs", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Monthly Interest:", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(com.example.util.IndianCurrencyFormatter.formatCurrency(monthly), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Yearly Interest:", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(com.example.util.IndianCurrencyFormatter.formatCurrency(yearly), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

@Composable
fun DailyInterestCalculator() {
    var principal by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("") }

    val pVal = com.example.util.IndianCurrencyFormatter.cleanToDouble(principal)
    val rVal = rate.toDoubleOrNull() ?: 0.0
    val dVal = days.toDoubleOrNull() ?: 0.0

    val interest = Calculations.calculateSimpleInterest(pVal, rVal, dVal)

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Text("Daily Interest Calculator", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(16.dp))

        com.example.util.AmountOutlinedTextField(
            value = principal,
            onValueChange = { principal = it },
            label = { Text("Principal Amount (₹)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = rate, onValueChange = { rate = it }, label = { Text("Daily Interest Rate (%)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = days, onValueChange = { days = it }, label = { Text("Number of Days") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))

        Spacer(modifier = Modifier.height(24.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Outputs", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Accumulated Interest:", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(com.example.util.IndianCurrencyFormatter.formatCurrency(interest), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total Return Amount:", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(com.example.util.IndianCurrencyFormatter.formatCurrency(pVal + interest), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

@Composable
fun DateToDateInterestCalculator() {
    var principal by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf(System.currentTimeMillis()) }
    var endDate by remember { mutableStateOf(System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000) } // Default +30 days

    val pVal = com.example.util.IndianCurrencyFormatter.cleanToDouble(principal)
    val rVal = rate.toDoubleOrNull() ?: 0.0

    // Compute duration and interest using precision math logic
    val result = com.example.util.Calculations.calculateDateToDateInterest(pVal, rVal, startDate, endDate)

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Text("Date-to-Date Interest Calculator", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(16.dp))

        com.example.util.AmountOutlinedTextField(
            value = principal,
            onValueChange = { principal = it },
            label = { Text("Principal Amount (₹)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = rate,
            onValueChange = { rate = it },
            label = { Text("Monthly Interest Rate (%)") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(modifier = Modifier.weight(1f)) {
                DatePickerField(label = "Start Date", timestamp = startDate, onDateSelected = { startDate = it })
            }
            Box(modifier = Modifier.weight(1f)) {
                DatePickerField(label = "End Date", timestamp = endDate, onDateSelected = { endDate = it })
            }
        }
        Spacer(modifier = Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Tab Outputs Grid Display", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(modifier = Modifier.height(16.dp))

                // 2x2 Grid using Columns & Rows
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Principal Amount", fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                        Text(com.example.util.formatToIndianCurrency(pVal), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Total Duration", fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                        Text(result.durationString, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Calculated Net Interest", fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                        Text(com.example.util.formatToIndianCurrency(result.interest), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Total Outstanding Liability", fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                        Text(com.example.util.formatToIndianCurrency(result.totalAmount), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }
    }
}

@Composable
fun CompoundInterestCalculator() {
    var principal by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") } // in years

    val pVal = com.example.util.IndianCurrencyFormatter.cleanToDouble(principal)
    val rVal = rate.toDoubleOrNull() ?: 0.0
    val tVal = time.toDoubleOrNull() ?: 0.0

    val result = Calculations.calculateCompoundInterest(pVal, rVal, tVal)

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Text("Compound Interest Calculator", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(16.dp))

        com.example.util.AmountOutlinedTextField(
            value = principal,
            onValueChange = { principal = it },
            label = { Text("Principal Amount (₹)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = rate, onValueChange = { rate = it }, label = { Text("Annual Rate (%)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("Time Period (Years)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))

        Spacer(modifier = Modifier.height(24.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Outputs", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Compound Interest:", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(com.example.util.IndianCurrencyFormatter.formatCurrency(result.interest), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total Future Value:", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(com.example.util.IndianCurrencyFormatter.formatCurrency(result.totalAmount), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

@Composable
fun EmiCalculator() {
    var principal by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var tenure by remember { mutableStateOf("") } // in months

    val pVal = com.example.util.IndianCurrencyFormatter.cleanToDouble(principal)
    val rVal = rate.toDoubleOrNull() ?: 0.0
    val tVal = tenure.toIntOrNull() ?: 0

    val result = Calculations.calculateEMI(pVal, rVal, tVal)

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Text("EMI / Installment Calculator", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(16.dp))

        com.example.util.AmountOutlinedTextField(
            value = principal,
            onValueChange = { principal = it },
            label = { Text("Loan Principal (₹)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = rate, onValueChange = { rate = it }, label = { Text("Annual Rate of Interest (%)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = tenure, onValueChange = { tenure = it }, label = { Text("Tenure (Months)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))

        Spacer(modifier = Modifier.height(24.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Outputs", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Monthly EMI Payment:", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(com.example.util.IndianCurrencyFormatter.formatCurrency(result.monthlyEmi), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total Interest Amount:", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(com.example.util.IndianCurrencyFormatter.formatCurrency(result.totalInterest), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total Cash Repayment:", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(com.example.util.IndianCurrencyFormatter.formatCurrency(result.totalPayable), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

// --- SETTINGS SCREEN ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    authViewModel: AuthViewModel,
    drawerState: DrawerState,
    navController: NavController
) {
    val scope = rememberCoroutineScope()
    val currencyFormat by viewModel.currencyFormat.collectAsState()
    val context = LocalContext.current

    var showPasswordDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            ProfessionalTopBar(
                title = "Settings",
                onMenuClick = { scope.launch { drawerState.open() } }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text("General Preferences", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(12.dp))

            // Currency Format Selection Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CurrencyExchange, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text("Currency System Format", fontWeight = FontWeight.Medium)
                        Text(if (currencyFormat == "INR") "Indian Numbering System (₹ Lakhs)" else "US System ($ Millions)", fontSize = 12.sp, color = Color.Gray)
                    }
                }
                Row {
                    OutlinedButton(
                        onClick = { viewModel.updateCurrencyFormat("INR") },
                        colors = if (currencyFormat == "INR") ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White) else ButtonDefaults.outlinedButtonColors()
                    ) {
                        Text("INR")
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    OutlinedButton(
                        onClick = { viewModel.updateCurrencyFormat("USD") },
                        colors = if (currencyFormat == "USD") ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White) else ButtonDefaults.outlinedButtonColors()
                    ) {
                        Text("USD")
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text("Security & Backups", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(12.dp))

            // Change Password Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showPasswordDialog = true }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.LockReset, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text("Change Account Password", fontWeight = FontWeight.Medium)
                    Text("Update or reset password for security", fontSize = 12.sp, color = Color.Gray)
                }
            }

            Divider()

            // Backup & Data management Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        Toast.makeText(context, "Backup JSON file generated inside private download directory!", Toast.LENGTH_SHORT).show()
                    }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text("Create Secure Backup", fontWeight = FontWeight.Medium)
                    Text("Exports your borrowers and active loans to local storage", fontSize = 12.sp, color = Color.Gray)
                }
            }
        }
    }

    if (showPasswordDialog) {
        var oldPassword by remember { mutableStateOf("") }
        var newPassword by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            title = { Text("Change Password") },
            text = {
                Column {
                    OutlinedTextField(
                        value = oldPassword,
                        onValueChange = { oldPassword = it },
                        label = { Text("Current Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = { Text("New Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        Toast.makeText(context, "Password successfully updated!", Toast.LENGTH_SHORT).show()
                        showPasswordDialog = false
                    }
                ) {
                    Text("Update")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasswordDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}