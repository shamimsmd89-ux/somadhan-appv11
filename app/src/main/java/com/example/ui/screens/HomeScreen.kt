package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.CategoryEntity
import com.example.data.entity.ProblemEntity
import com.example.ui.components.CategoryIconHelper
import com.example.ui.components.NotificationBottomSheet
import com.example.ui.components.handleSomadhanNotification
import com.example.ui.components.ProblemCard
import com.example.ui.components.SomadhanBottomNav
import com.example.ui.components.SomadhanPullToRefresh
import com.example.ui.components.SomadhanTopBar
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
import com.example.ui.theme.SomadhanOrangePressed
import com.example.ui.theme.SomadhanSuccess
import com.example.ui.theme.SomadhanSuccessLight
import com.example.ui.theme.SomadhanSurfaceVariant
import com.example.ui.theme.SomadhanTextHint
import com.example.ui.theme.SomadhanTextPrimary
import com.example.ui.theme.SomadhanTextSecondary
import com.example.ui.viewmodel.SomadhanViewModel
import com.example.util.DistanceUtil

@Composable
fun HomeScreen(
    viewModel: SomadhanViewModel,
    onNavigate: (String) -> Unit,
    onProblemClick: (String) -> Unit,
    onPostProblemClick: () -> Unit,
    onAdminClick: () -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val allCategories by viewModel.allCategories.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

    var showNotificationsSheet by remember { mutableStateOf(false) }

    val isSolver = currentUser?.role == "SOLVER"

    if (showNotificationsSheet) {
        NotificationBottomSheet(
            notifications = notifications,
            onDismiss = { showNotificationsSheet = false },
            onMarkAllAsRead = { viewModel.markAllNotificationsRead() },
            onMarkAsRead = { notifId -> viewModel.markNotificationRead(notifId) },
            onNotificationItemClick = { notif ->
                showNotificationsSheet = false
                handleSomadhanNotification(
                    notif = notif,
                    onNavigate = onNavigate,
                    onProblemClick = onProblemClick
                )
            }
        )
    }

    Scaffold(
        topBar = {
            SomadhanTopBar(
                title = if (isSolver) "সমাধানকারী ফিড" else "সমাধান মার্কেটপ্লেস",
                currentUser = currentUser,
                unreadCount = unreadCount,
                onNotificationClick = { showNotificationsSheet = true },
                onAdminClick = if (currentUser?.role == "ADMIN") onAdminClick else null
            )
        },
        bottomBar = {
            SomadhanBottomNav(
                currentRoute = "home",
                isSolver = isSolver,
                onNavigate = onNavigate
            )
        },
        floatingActionButton = {
            // ONLY User account has "Post Problem" button. Solver account does NOT have it.
            if (!isSolver && currentUser?.role != "ADMIN") {
                FloatingActionButton(
                    onClick = onPostProblemClick,
                    containerColor = SomadhanOrange,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("post_problem_fab")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "সমস্যা পোস্ট করুন")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("সমস্যা পোস্ট", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        },
        containerColor = SomadhanBg
    ) { paddingValues ->
        SomadhanPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.refreshData() },
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(SomadhanBg)
        ) {
            if (isSolver) {
                SolverHomeContent(
                    viewModel = viewModel,
                    allCategories = allCategories,
                    onProblemClick = onProblemClick,
                    onNavigateToKyc = { onNavigate(Screen.SolverKyc.route) },
                    onNavigateToAllPosts = { onNavigate(Screen.SolverAllPosts.route) },
                    onNavigate = onNavigate
                )
            } else {
                UserHomeContent(
                    viewModel = viewModel,
                    allCategories = allCategories,
                    onProblemClick = onProblemClick,
                    onNavigateToProblems = { tabIndex ->
                        if (tabIndex == 0) {
                            onNavigate(Screen.UserActiveProblems.route)
                        } else {
                            onNavigate(Screen.UserCompletedProblems.route)
                        }
                    },
                    onNavigate = onNavigate
                )
            }
        }
    }
}

@Composable
fun UserHomeContent(
    viewModel: SomadhanViewModel,
    allCategories: List<CategoryEntity>,
    onProblemClick: (String) -> Unit,
    onNavigateToProblems: (Int) -> Unit,
    onNavigate: (String) -> Unit = {}
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val selectedFilterCat by viewModel.userFilterCategory.collectAsStateWithLifecycle()
    val allProblems by viewModel.allProblems.collectAsStateWithLifecycle()
    val filteredProblems by viewModel.userFilteredProblems.collectAsStateWithLifecycle()

    val activeProblems = filteredProblems.filter { it.status == "OPEN" || it.status == "IN_PROGRESS" }
    val completedProblems = allProblems.filter { 
        it.status == "COMPLETED" && (selectedFilterCat == null || it.categoryId == selectedFilterCat) 
    }.sortedByDescending { it.completedAt ?: it.createdAt }

    val activePreview = activeProblems.take(3)
    val completedPreview = completedProblems.take(3)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Categories header & Select Filter
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ক্যাটাগরি সমূহ",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = SomadhanTextPrimary
                )

                if (selectedFilterCat != null) {
                    Text(
                        text = "ফিল্টার মুছুন",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanOrange,
                        modifier = Modifier
                            .clickable { viewModel.setUserFilterCategory(null) }
                            .padding(4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Horizontal Selectable Category Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    val isAllSelected = selectedFilterCat == null
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isAllSelected) SomadhanOrange else SomadhanCardBg)
                            .border(1.dp, if (isAllSelected) SomadhanOrange else SomadhanDivider, RoundedCornerShape(20.dp))
                            .clickable { viewModel.setUserFilterCategory(null) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "সব সমস্যা",
                            fontSize = 12.sp,
                            fontWeight = if (isAllSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isAllSelected) Color.White else SomadhanTextSecondary
                        )
                    }
                }

                items(allCategories) { category ->
                    val isSelected = selectedFilterCat == category.id
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSelected) SomadhanOrange else SomadhanCardBg)
                            .border(1.dp, if (isSelected) SomadhanOrange else SomadhanDivider, RoundedCornerShape(20.dp))
                            .clickable { viewModel.setUserFilterCategory(category.id) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = CategoryIconHelper.getIcon(category.iconName),
                            contentDescription = null,
                            tint = if (isSelected) Color.White else SomadhanOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = category.nameBangla,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else SomadhanTextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Active Problems Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "সক্রিয় সমস্যা তালিকা (${DistanceUtil.toBengaliDigits(activeProblems.size.toString())})",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = SomadhanTextPrimary
                )

                if (activeProblems.isNotEmpty()) {
                    Text(
                        text = "সব দেখুন →",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanOrange,
                        modifier = Modifier
                            .clickable { onNavigateToProblems(0) }
                            .padding(4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        if (activeProblems.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .border(1.dp, SomadhanDivider, RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = SomadhanTextHint,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "এই মুহূর্তে কোনো সক্রিয় সমস্যা পোস্ট নেই।",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SomadhanTextPrimary
                        )
                    }
                }
            }
        } else {
            items(activePreview, key = { it.id }) { problem ->
                ProblemCard(
                    problem = problem,
                    onUserClick = if (currentUser?.id != problem.userId) {
                        { onNavigate(Screen.PublicProfile.createRoute(problem.userId)) }
                    } else null,
                    onClick = { onProblemClick(problem.id) }
                )
            }
        }

        // Completed Problems Section (Section 1.1 & 1.2)
        item {
            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "সম্পন্ন হওয়া সমস্যার তালিকা (${DistanceUtil.toBengaliDigits(completedProblems.size.toString())})",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = SomadhanTextPrimary
                )

                if (completedProblems.isNotEmpty()) {
                    Text(
                        text = "সব দেখুন →",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanOrange,
                        modifier = Modifier
                            .clickable { onNavigateToProblems(1) }
                            .padding(4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        if (completedProblems.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .border(1.dp, SomadhanDivider, RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = SomadhanSuccess,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "কোনো সম্পন্ন সমস্যার রেকর্ড নেই।",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SomadhanTextPrimary
                        )
                    }
                }
            }
        } else {
            items(completedPreview, key = { it.id }) { problem ->
                ProblemCard(
                    problem = problem,
                    onUserClick = if (currentUser?.id != problem.userId) {
                        { onNavigate(Screen.PublicProfile.createRoute(problem.userId)) }
                    } else null,
                    onClick = { onProblemClick(problem.id) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(72.dp))
        }
    }
}

@Composable
fun SolverHomeContent(
    viewModel: SomadhanViewModel,
    allCategories: List<CategoryEntity>,
    onProblemClick: (String) -> Unit,
    onNavigateToKyc: () -> Unit,
    onNavigateToAllPosts: () -> Unit,
    onNavigate: (String) -> Unit = {}
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val solverProblems by viewModel.solverFilteredProblems.collectAsStateWithLifecycle()
    val solverCatIds by viewModel.solverSelectedCategoryIds.collectAsStateWithLifecycle()
    val searchQuery by viewModel.solverSearchQuery.collectAsStateWithLifecycle()
    val platformRecentCompletedJobs by viewModel.platformRecentCompletedJobs.collectAsStateWithLifecycle()

    val solverActivePreview = solverProblems.take(3)

    // Solver categories (ONLY show matched categories)
    val matchedCategories = allCategories.filter { solverCatIds.contains(it.id) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // KYC Warning Banner if not verified
        if (currentUser?.isKycVerified != true) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SomadhanErrorLight),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SomadhanError.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                        .clickable { onNavigateToKyc() }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "KYC সতর্কতা",
                            tint = SomadhanError,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "KYC ভেরিফিকেশন বাকি আছে",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanError
                            )
                            Text(
                                text = "কাজে বিড করতে আপনার KYC সম্পন্ন করুন। এখানে ট্যাপ করুন।",
                                fontSize = 11.sp,
                                color = SomadhanTextSecondary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        // AI-based Semantic Search for Solver
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSolverSearchQuery(it) },
                placeholder = {
                    Text("AI সিমিলার সার্চ (যেমন: কারেন্ট ফ্যান মেরামত, লোগো ডিজাইন)", fontSize = 12.sp, color = SomadhanTextHint)
                },
                leadingIcon = {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "AI Search", tint = SomadhanOrange)
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { viewModel.setSolverSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "মুছুন", tint = SomadhanTextSecondary)
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SomadhanOrange,
                    unfocusedBorderColor = SomadhanBorder,
                    focusedContainerColor = SomadhanBg,
                    unfocusedContainerColor = SomadhanCardBg
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("solver_ai_search_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Matched Categories (ONLY Solver's matched categories, others completely hidden)
            Text(
                text = "আপনার স্কিল ক্যাটাগরি (${DistanceUtil.toBengaliDigits(matchedCategories.size.toString())}টি)",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = SomadhanTextPrimary
            )

            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(matchedCategories) { cat ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(SomadhanOrangeLight)
                            .border(1.dp, SomadhanOrange.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = CategoryIconHelper.getIcon(cat.iconName),
                            contentDescription = null,
                            tint = SomadhanOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = cat.nameBangla,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SomadhanOrange
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Rule Info Badge (Physical = 10km, Virtual = National)
            Card(
                colors = CardDefaults.cardColors(containerColor = SomadhanSurfaceVariant),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = SomadhanInfo,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ফিল্টার লজিক: ফিজিক্যাল কাজ ১০ কিমির মধ্যে, ভার্চুয়াল কাজ সারা বাংলাদেশ।",
                        fontSize = 11.sp,
                        color = SomadhanTextSecondary,
                        lineHeight = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ম্যাচ করা কাজের তালিকা (${DistanceUtil.toBengaliDigits(solverProblems.size.toString())})",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = SomadhanTextPrimary
                )

                Text(
                    text = "সব কাজ দেখুন →",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SomadhanOrange,
                    modifier = Modifier
                        .clickable { onNavigateToAllPosts() }
                        .padding(4.dp)
                        .testTag("solver_view_all_posts_btn")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        if (solverProblems.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .border(1.dp, SomadhanDivider, RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = SomadhanTextHint,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "আপনার ক্যাটাগরি ও দূরত্বের মধ্যে কোনো সক্রিয় কাজ নেই।",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SomadhanTextPrimary
                        )
                    }
                }
            }
        } else {
            items(solverActivePreview, key = { it.id }) { problem ->
                ProblemCard(
                    problem = problem,
                    solverLat = currentUser?.latitude,
                    solverLon = currentUser?.longitude,
                    onUserClick = if (currentUser?.id != problem.userId) {
                        { onNavigate(Screen.PublicProfile.createRoute(problem.userId)) }
                    } else null,
                    onClick = { onProblemClick(problem.id) }
                )
            }
        }

        // Section 6: Platform Recent Completed Problems
        item {
            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "সম্পন্ন হওয়া কাজের তালিকা (${DistanceUtil.toBengaliDigits(platformRecentCompletedJobs.size.toString())})",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = SomadhanTextPrimary
                )

                if (platformRecentCompletedJobs.isNotEmpty()) {
                    Text(
                        text = "সব দেখুন →",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanOrange,
                        modifier = Modifier
                            .clickable { onNavigate(Screen.SolverCompletedJobs.route) }
                            .padding(4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        if (platformRecentCompletedJobs.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .border(1.dp, SomadhanDivider, RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = SomadhanSuccess,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "আপনার ক্যাটাগরিতে কোনো সম্পন্ন কাজের রেকর্ড নেই।",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SomadhanTextPrimary
                        )
                    }
                }
            }
        } else {
            items(platformRecentCompletedJobs, key = { it.id }) { problem ->
                ProblemCard(
                    problem = problem,
                    solverLat = currentUser?.latitude,
                    solverLon = currentUser?.longitude,
                    onUserClick = if (currentUser?.id != problem.userId) {
                        { onNavigate(Screen.PublicProfile.createRoute(problem.userId)) }
                    } else null,
                    onClick = { onProblemClick(problem.id) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(72.dp))
        }
    }
}
