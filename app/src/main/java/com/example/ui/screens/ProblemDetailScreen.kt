package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.BidEntity
import kotlinx.coroutines.delay
import com.example.ui.components.StatusBadge
import com.example.ui.components.UrgencyBadge
import com.example.ui.components.UserVerificationBadge
import com.example.ui.components.YellowVerifiedBadge
import com.example.ui.navigation.Screen
import com.example.ui.theme.SomadhanBg
import com.example.ui.theme.SomadhanBorder
import com.example.ui.theme.SomadhanCardBg
import com.example.ui.theme.SomadhanDivider
import com.example.ui.theme.SomadhanError
import com.example.ui.theme.SomadhanErrorLight
import com.example.ui.theme.SomadhanInfo
import com.example.ui.theme.SomadhanInfoLight
import com.example.ui.theme.SomadhanOrange
import com.example.ui.theme.SomadhanOrangeLight
import com.example.ui.theme.SomadhanSuccess
import com.example.ui.theme.SomadhanSuccessLight
import com.example.ui.theme.SomadhanTextHint
import com.example.ui.theme.SomadhanTextPrimary
import com.example.ui.theme.SomadhanTextSecondary
import com.example.ui.theme.SomadhanYellowVerified
import com.example.ui.viewmodel.SomadhanViewModel
import com.example.util.DistanceUtil
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProblemDetailScreen(
    problemId: String,
    viewModel: SomadhanViewModel,
    onNavigateBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onNavigateToKyc: () -> Unit,
    onNavigate: (String) -> Unit = {}
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val problem by viewModel.selectedProblem.collectAsStateWithLifecycle()
    val bids by viewModel.problemBids.collectAsStateWithLifecycle()
    val escrow by remember(problemId) { viewModel.getEscrowForProblem(problemId) }
        .collectAsStateWithLifecycle(initialValue = null)
    val pendingCharges by remember(problemId) { viewModel.getPendingAdditionalCharges(problemId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var showCompleteDialog by remember { mutableStateOf(false) }
    var ratingStars by remember { mutableIntStateOf(5) }
    var reviewComment by remember { mutableStateOf("") }

    var showAddChargeDialog by remember { mutableStateOf(false) }
    var chargeReason by remember { mutableStateOf("") }
    var chargeAmountStr by remember { mutableStateOf("") }
    var chargeError by remember { mutableStateOf<String?>(null) }

    var bidAmountStr by remember { mutableStateOf("") }
    var bidMessage by remember { mutableStateOf("") }
    var bidEstimatedTime by remember { mutableStateOf("") }
    var bidError by remember { mutableStateOf<String?>(null) }
    var isPlacingBid by remember { mutableStateOf(false) }
    var isCheckingProblem by remember(problemId) { mutableStateOf(true) }

    LaunchedEffect(problemId) {
        isCheckingProblem = true
        viewModel.selectProblem(problemId)
        delay(1200)
        isCheckingProblem = false
    }

    val currentProblem = problem
    val isOwner = currentProblem?.userId == currentUser?.id
    val isSolver = currentUser?.role == "SOLVER"
    val isKycVerified = currentUser?.isKycVerified == true
    val userBid = bids.find { it.solverId == currentUser?.id }

    // Rating & Completion Dialog
    if (showCompleteDialog && currentProblem != null) {
        AlertDialog(
            onDismissRequest = { showCompleteDialog = false },
            title = {
                Text(
                    text = "কাজ সম্পন্ন ও রেটিং দিন",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = SomadhanTextPrimary
                )
            },
            text = {
                Column {
                    Text(
                        text = "সমাধানকারী ${currentProblem.acceptedSolverName ?: ""}-এর কাজ কেমন লেগেছে?",
                        fontSize = 13.sp,
                        color = SomadhanTextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Star Rating Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        (1..5).forEach { star ->
                            IconButton(onClick = { ratingStars = star }) {
                                Icon(
                                    imageVector = if (star <= ratingStars) Icons.Filled.Star else Icons.Outlined.Star,
                                    contentDescription = "$star স্টার",
                                    tint = SomadhanYellowVerified,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = reviewComment,
                        onValueChange = { reviewComment = it },
                        placeholder = { Text("একটি মন্তব্য লিখুন (ঐচ্ছিক)...", fontSize = 13.sp, color = SomadhanTextHint) },
                        minLines = 2,
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SomadhanOrange,
                            unfocusedBorderColor = SomadhanBorder,
                            focusedContainerColor = SomadhanBg,
                            unfocusedContainerColor = SomadhanCardBg
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCompleteDialog = false
                        viewModel.markProblemCompleted(
                            problem = currentProblem,
                            stars = ratingStars,
                            reviewComment = reviewComment,
                            onSuccess = {}
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange)
                ) {
                    Text("সম্পন্ন করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCompleteDialog = false }) {
                    Text("বাতিল", color = SomadhanTextSecondary)
                }
            }
        )
    }

    // Additional Charge Dialog (for Solver)
    if (showAddChargeDialog && currentProblem != null) {
        AlertDialog(
            onDismissRequest = {
                showAddChargeDialog = false
                chargeReason = ""
                chargeAmountStr = ""
                chargeError = null
            },
            title = {
                Text(
                    text = "অতিরিক্ত বিল যোগ করুন",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = SomadhanTextPrimary
                )
            },
            text = {
                Column {
                    Text(
                        text = "কাজের প্রয়োজনে অতিরিক্ত খরচের কারণ ও পরিমাণ লিখুন। ব্যবহারকারী গ্রহণ করলে এটি Escrow-এ যুক্ত হবে।",
                        fontSize = 13.sp,
                        color = SomadhanTextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = chargeReason,
                        onValueChange = {
                            chargeReason = it
                            chargeError = null
                        },
                        label = { Text("খরচের কারণ *") },
                        placeholder = { Text("যেমন: নতুন পার্টস ক্রয়") },
                        isError = chargeError != null && chargeReason.isBlank(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SomadhanOrange,
                            unfocusedBorderColor = SomadhanBorder,
                            focusedContainerColor = SomadhanBg,
                            unfocusedContainerColor = SomadhanCardBg
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("charge_reason_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = chargeAmountStr,
                        onValueChange = { input ->
                            if (input.all { it.isDigit() }) {
                                chargeAmountStr = input
                                chargeError = null
                            }
                        },
                        label = { Text("টাকার পরিমাণ (৳) *") },
                        placeholder = { Text("যেমন: 500") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = chargeError != null && (chargeAmountStr.toDoubleOrNull() ?: 0.0) <= 0,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SomadhanOrange,
                            unfocusedBorderColor = SomadhanBorder,
                            focusedContainerColor = SomadhanBg,
                            unfocusedContainerColor = SomadhanCardBg
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("charge_amount_input")
                    )

                    if (chargeError != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = chargeError ?: "",
                            color = SomadhanError,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amount = chargeAmountStr.toDoubleOrNull() ?: 0.0
                        if (chargeReason.isBlank()) {
                            chargeError = "অনুগ্রহ করে কারণ লিখুন"
                            return@Button
                        }
                        if (amount <= 0) {
                            chargeError = "সঠিক টাকার পরিমাণ দিন (০-এর বেশি)"
                            return@Button
                        }
                        viewModel.requestAdditionalCharge(currentProblem, chargeReason.trim(), amount)
                        showAddChargeDialog = false
                        viewModel.showToast("অতিরিক্ত বিলের অনুরোধ সফলভাবে পাঠানো হয়েছে!")
                        chargeReason = ""
                        chargeAmountStr = ""
                        chargeError = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                    modifier = Modifier.testTag("submit_charge_button")
                ) {
                    Text("পাঠান")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddChargeDialog = false
                    chargeReason = ""
                    chargeAmountStr = ""
                    chargeError = null
                }) {
                    Text("বাতিল", color = SomadhanTextSecondary)
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "সমস্যার বিস্তারিত",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = SomadhanTextPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "ফিরে যান",
                            tint = SomadhanTextPrimary
                        )
                    }
                },
                actions = {
                    if (currentProblem != null && (isOwner || currentProblem.acceptedSolverId == currentUser?.id)) {
                        IconButton(
                            onClick = { onOpenChat(currentProblem.id) },
                            modifier = Modifier.testTag("open_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Message,
                                contentDescription = "চ্যাট",
                                tint = SomadhanOrange
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SomadhanBg),
                modifier = Modifier.border(1.dp, SomadhanDivider)
            )
        },
        containerColor = SomadhanBg
    ) { paddingValues ->
        if (currentProblem == null) {
            if (isCheckingProblem) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = SomadhanOrange)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "সমস্যার বিস্তারিত লোড হচ্ছে...",
                            fontSize = 14.sp,
                            color = SomadhanTextSecondary
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Not Found",
                            tint = SomadhanTextHint,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "সমস্যাটি খুঁজে পাওয়া যায়নি",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = SomadhanTextPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "সমস্যাটি সম্পন্ন বা সমাপ্ত হয়ে থাকতে পারে অথবা বিজ্ঞপ্তিটির লিঙ্ক পরিবর্তিত হয়েছে।",
                            fontSize = 13.sp,
                            color = SomadhanTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = onNavigateBack,
                            colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("ফিরে যান", color = Color.White)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp)
            ) {
                item {
                    Spacer(modifier = Modifier.height(14.dp))

                    // Problem Status & Category Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(SomadhanOrangeLight)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = currentProblem.categoryName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SomadhanOrange
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            UrgencyBadge(urgency = currentProblem.urgency)
                        }
                        StatusBadge(status = currentProblem.status)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Problem Title
                    Text(
                        text = currentProblem.title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanTextPrimary
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Description Box
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SomadhanDivider, RoundedCornerShape(10.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "বিস্তারিত সমস্যা:",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanTextSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = currentProblem.description,
                                fontSize = 14.sp,
                                color = SomadhanTextPrimary,
                                lineHeight = 20.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Location & Budget Meta Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SomadhanBg),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SomadhanDivider, RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("পোস্টকারী", fontSize = 11.sp, color = SomadhanTextHint)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(enabled = currentUser?.id != currentProblem.userId) {
                                                onNavigate(Screen.PublicProfile.createRoute(currentProblem.userId))
                                            }
                                            .padding(vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = currentProblem.userName,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SomadhanTextPrimary
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        UserVerificationBadge(role = "USER")
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("বাজেট রেঞ্জ", fontSize = 11.sp, color = SomadhanTextHint)
                                    Text(
                                        text = Formatters.formatTakaRange(currentProblem.minBudget, currentProblem.maxBudget),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SomadhanOrange
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = SomadhanOrange, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = currentProblem.userAddress,
                                        fontSize = 12.sp,
                                        color = SomadhanTextSecondary
                                    )
                                }

                                Text(
                                    text = Formatters.formatTimeAgo(currentProblem.createdAt),
                                    fontSize = 11.sp,
                                    color = SomadhanTextHint
                                )
                            }
                        }
                    }

                    // Problem Status Specific Actions (In progress / Completed / Accepted Solver Info)
                    if (currentProblem.status == "IN_PROGRESS") {
                        Spacer(modifier = Modifier.height(14.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SomadhanOrangeLight),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, SomadhanOrange.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "কাজটি বর্তমানে চলমান রয়েছে",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SomadhanOrange
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "নির্বাচিত সমাধানকারী: ${currentProblem.acceptedSolverName ?: ""} (চুক্তি: ৳ ${currentProblem.acceptedAmount?.toInt() ?: 0})",
                                    fontSize = 12.sp,
                                    color = SomadhanTextPrimary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable(enabled = currentProblem.acceptedSolverId != null && currentUser?.id != currentProblem.acceptedSolverId) {
                                            currentProblem.acceptedSolverId?.let { solverId ->
                                                onNavigate(Screen.PublicProfile.createRoute(solverId))
                                            }
                                        }
                                        .padding(vertical = 2.dp)
                                )

                                if (escrow != null && escrow?.status != "RELEASED") {
                                    val totalEscrow = (escrow?.baseAmount ?: 0.0) + (escrow?.extraAmount ?: 0.0)
                                    val extraAmt = escrow?.extraAmount ?: 0.0
                                    val baseAmt = escrow?.baseAmount ?: 0.0

                                    Spacer(modifier = Modifier.height(6.dp))
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = SomadhanBg),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp)
                                            .border(1.dp, SomadhanBorder, RoundedCornerShape(8.dp))
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("মূল বিড মূল্য:", fontSize = 12.sp, color = SomadhanTextSecondary)
                                                Text("৳ ${baseAmt.toInt()}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SomadhanTextPrimary)
                                            }

                                            if (extraAmt > 0.0) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text("অতিরিক্ত বিল (গৃহীত):", fontSize = 12.sp, color = SomadhanTextSecondary)
                                                    Text("৳ ${extraAmt.toInt()}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SomadhanOrange)
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Divider(color = SomadhanBorder, thickness = 1.dp)
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text("মোট প্রদেয় (Escrow):", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SomadhanTextPrimary)
                                                    Text("৳ ${totalEscrow.toInt()}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SomadhanSuccess)
                                                }
                                            }
                                            
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "🔒 ৳ ${totalEscrow.toInt()} Escrow-এ সুরক্ষিত আছে",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SomadhanSuccess
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onOpenChat(currentProblem.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Message, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("চ্যাট করুন", fontSize = 12.sp)
                                    }

                                    if (isOwner) {
                                        Button(
                                            onClick = { showCompleteDialog = true },
                                            colors = ButtonDefaults.buttonColors(containerColor = SomadhanSuccess),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.weight(1f).testTag("complete_job_button")
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("কাজ সম্পন্ন", fontSize = 12.sp)
                                        }
                                    }
                                }

                                if (currentUser?.id == currentProblem.acceptedSolverId) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Button(
                                        onClick = { showAddChargeDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("add_extra_charge_button")
                                    ) {
                                        Text("➕ অতিরিক্ত বিল যোগ করুন", fontSize = 12.sp)
                                    }
                                }

                                if (isOwner && pendingCharges.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "অতিরিক্ত বিলের অনুরোধ:",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SomadhanTextPrimary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    pendingCharges.forEach { charge ->
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp)
                                                .border(1.dp, SomadhanOrange.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = charge.reason,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = SomadhanTextPrimary
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = "৳ ${charge.amount.toInt()}",
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = SomadhanOrange
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(
                                                        onClick = { viewModel.respondToAdditionalCharge(charge, accept = true) },
                                                        colors = ButtonDefaults.buttonColors(containerColor = SomadhanSuccess),
                                                        shape = RoundedCornerShape(6.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("accept_charge_${charge.id}")
                                                    ) {
                                                        Text("✅ গ্রহণ করুন", fontSize = 11.sp, color = Color.White)
                                                    }
                                                    Button(
                                                        onClick = { viewModel.respondToAdditionalCharge(charge, accept = false) },
                                                        colors = ButtonDefaults.buttonColors(containerColor = SomadhanError),
                                                        shape = RoundedCornerShape(6.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("reject_charge_${charge.id}")
                                                    ) {
                                                        Text("❌ প্রত্যাখ্যান করুন", fontSize = 11.sp, color = Color.White)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (currentProblem.status == "COMPLETED") {
                        Spacer(modifier = Modifier.height(14.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SomadhanSuccessLight),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, SomadhanSuccess.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SomadhanSuccess, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("কাজটি সফলভাবে সম্পন্ন হয়েছে!", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SomadhanSuccess)
                                    Text("সমাধানকারীকে অর্থ প্রদান ও রেটিং প্রদান করা হয়েছে।", fontSize = 11.sp, color = SomadhanTextSecondary)
                                }
                            }
                        }
                    }

                    // SOLVER BIDDING SECTION
                    if (isSolver && currentProblem.status == "OPEN" && !isOwner) {
                        Spacer(modifier = Modifier.height(18.dp))

                        val solverCategories = currentUser?.solverCategories?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
                        val isCategoryMatched = solverCategories.contains(currentProblem.categoryId)

                        if (!isCategoryMatched) {
                            // Category not matched - Requirement 11.4
                            Card(
                                colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, SomadhanDivider, RoundedCornerShape(12.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Info, contentDescription = null, tint = SomadhanInfo, modifier = Modifier.size(24.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text("ক্যাটাগরি ম্যাচ করছে না", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SomadhanTextPrimary)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "এই পোস্টটি আপনার ক্যাটাগরির সাথে ম্যাচ করছে না। আপনি শুধুমাত্র আপনার প্রোফাইলে নির্বাচিত স্কিল ক্যাটাগরির কাজগুলোতে বিড করতে পারবেন।",
                                            fontSize = 12.sp,
                                            color = SomadhanTextSecondary,
                                            lineHeight = 17.sp
                                        )
                                    }
                                }
                            }
                        } else if (!isKycVerified) {
                            // Locked bidding for unverified solvers
                            Card(
                                colors = CardDefaults.cardColors(containerColor = SomadhanErrorLight),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, SomadhanError.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                    .clickable { onNavigateToKyc() }
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Lock, contentDescription = null, tint = SomadhanError, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("বিড করার অপশন লক রয়েছে", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SomadhanError)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "বিড জমা দিতে KYC ভেরিফিকেশন সম্পন্ন করা আবশ্যক। অনুগ্রহ করে এখানে ট্যাপ করে KYC ফর্ম পূরণ করুন।",
                                        fontSize = 12.sp,
                                        color = SomadhanTextSecondary
                                    )
                                }
                            }
                        } else if (currentUser?.isRestricted == true) {
                            // Locked bidding for restricted solvers
                            Card(
                                colors = CardDefaults.cardColors(containerColor = SomadhanErrorLight),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, SomadhanError.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Lock, contentDescription = null, tint = SomadhanError, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("বিড করার সুবিধা সাময়িকভাবে স্থগিত", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SomadhanError)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "আপনার অ্যাকাউন্টটি সাময়িকভাবে রেস্ট্রিক্ট (সীমিত) করা হয়েছে। আপনি এই মুহূর্তে নতুন কোনো বিড বা সমাধান প্রস্তাব পাঠাতে পারবেন না। বিস্তারিত জানতে অ্যাডমিনের সাথে যোগাযোগ করুন।",
                                        fontSize = 12.sp,
                                        color = SomadhanTextSecondary
                                    )
                                }
                            }
                        } else if (userBid != null) {
                            // Solver has already placed bid
                            Card(
                                colors = CardDefaults.cardColors(containerColor = SomadhanOrangeLight),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, SomadhanOrange.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("আপনার জমাকৃত বিড", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SomadhanOrange)
                                        StatusBadge(status = userBid.status)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("বিড মূল্য: ৳ ${userBid.amount.toInt()}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SomadhanTextPrimary)
                                    Text("সময়: ${userBid.estimatedTime}", fontSize = 12.sp, color = SomadhanTextSecondary)
                                    Text("বার্তা: ${userBid.message}", fontSize = 12.sp, color = SomadhanTextSecondary)
                                }
                            }
                        } else {
                            // Active bidding form for verified solver
                            Card(
                                colors = CardDefaults.cardColors(containerColor = SomadhanBg),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, SomadhanOrange, RoundedCornerShape(14.dp))
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("এই সমস্যায় বিড করুন", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = SomadhanTextPrimary)
                                    Spacer(modifier = Modifier.height(10.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = bidAmountStr,
                                            onValueChange = { bidAmountStr = it; bidError = null },
                                            label = { Text("আপনার অফার (৳)") },
                                            placeholder = { Text("যেমন: 500") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = SomadhanOrange,
                                                unfocusedBorderColor = SomadhanBorder,
                                                focusedContainerColor = SomadhanBg,
                                                unfocusedContainerColor = SomadhanCardBg
                                            ),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.weight(1f).testTag("bid_amount_input")
                                        )

                                        OutlinedTextField(
                                            value = bidEstimatedTime,
                                            onValueChange = { bidEstimatedTime = it; bidError = null },
                                            label = { Text("আনুমানিক সময়") },
                                            placeholder = { Text("যেমন: ২ ঘণ্টা") },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = SomadhanOrange,
                                                unfocusedBorderColor = SomadhanBorder,
                                                focusedContainerColor = SomadhanBg,
                                                unfocusedContainerColor = SomadhanCardBg
                                            ),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.weight(1f).testTag("bid_time_input")
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    OutlinedTextField(
                                        value = bidMessage,
                                        onValueChange = { bidMessage = it; bidError = null },
                                        label = { Text("আপনার প্রস্তাব ও কাজের বর্ণনা") },
                                        placeholder = { Text("কীভাবে কাজটি সমাধান করবেন লিখুন...") },
                                        minLines = 2,
                                        maxLines = 3,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = SomadhanOrange,
                                            unfocusedBorderColor = SomadhanBorder,
                                            focusedContainerColor = SomadhanBg,
                                            unfocusedContainerColor = SomadhanCardBg
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("bid_msg_input")
                                    )

                                    if (bidError != null) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(text = bidError ?: "", fontSize = 11.sp, color = SomadhanError)
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Button(
                                        onClick = {
                                            if (currentUser?.isRestricted == true) {
                                                bidError = "আপনার একাউন্টটি সাময়িকভাবে রেস্ট্রিক্ট করা হয়েছে। বিড জমা দেওয়া যাবে না।"
                                                return@Button
                                            }
                                            val amount = bidAmountStr.toDoubleOrNull() ?: 0.0
                                            if (amount <= 0 || bidMessage.isBlank() || bidEstimatedTime.isBlank()) {
                                                bidError = "সঠিক মূল্য, সময় ও প্রস্তাবনা লিখুন।"
                                                return@Button
                                            }
                                            isPlacingBid = true
                                            viewModel.placeBid(
                                                problem = currentProblem,
                                                amount = amount,
                                                message = bidMessage,
                                                estimatedTime = bidEstimatedTime,
                                                onSuccess = {
                                                    isPlacingBid = false
                                                    bidAmountStr = ""
                                                    bidMessage = ""
                                                    bidEstimatedTime = ""
                                                },
                                                onError = {
                                                    isPlacingBid = false
                                                    bidError = it
                                                }
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(46.dp)
                                            .testTag("submit_bid_button")
                                    ) {
                                        if (isPlacingBid) {
                                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                                        } else {
                                            Text("বিড জমা দিন", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Bids List Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "সকল বিড (${DistanceUtil.toBengaliDigits(bids.size.toString())})",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = SomadhanTextPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (bids.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                                .border(1.dp, SomadhanDivider, RoundedCornerShape(10.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "এখনও কোনো বিড জমা পড়েনি।",
                                    fontSize = 13.sp,
                                    color = SomadhanTextHint
                                )
                            }
                        }
                    }
                } else {
                    items(bids, key = { it.id }) { bid ->
                        BidCard(
                            bid = bid,
                            isProblemOwner = isOwner,
                            isProblemOpen = currentProblem.status == "OPEN",
                            onAcceptBid = {
                                viewModel.acceptBid(currentProblem, bid, onSuccess = {})
                            },
                            onSolverClick = {
                                if (currentUser?.id != bid.solverId) {
                                    onNavigate(Screen.PublicProfile.createRoute(bid.solverId))
                                }
                            }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(40.dp))
                }
            }
        }
    }
}

@Composable
fun BidCard(
    bid: BidEntity,
    isProblemOwner: Boolean,
    isProblemOpen: Boolean,
    onAcceptBid: () -> Unit,
    onSolverClick: () -> Unit = {}
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SomadhanBg),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .border(1.dp, SomadhanDivider, RoundedCornerShape(12.dp))
            .testTag("bid_card_${bid.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSolverClick() }
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(SomadhanOrangeLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = SomadhanOrange, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = bid.solverName,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanTextPrimary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            UserVerificationBadge(role = "SOLVER", isKycVerified = true)
                        }
                        Text(
                            text = Formatters.formatTimeAgo(bid.createdAt),
                            fontSize = 10.sp,
                            color = SomadhanTextHint
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "৳ ${DistanceUtil.toBengaliDigits(bid.amount.toInt().toString())}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanOrange
                    )
                    StatusBadge(status = bid.status)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = bid.message,
                fontSize = 13.sp,
                color = SomadhanTextSecondary,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AccessTime, contentDescription = null, tint = SomadhanTextHint, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "সময়: ${bid.estimatedTime}",
                    fontSize = 11.sp,
                    color = SomadhanTextHint
                )
            }

            // If user is owner and problem is open, show Accept Bid button
            if (isProblemOwner && isProblemOpen && bid.status == "PENDING") {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onAcceptBid,
                    colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .testTag("accept_bid_button_${bid.id}")
                ) {
                    Text("বিড গ্রহণ করুন", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}
