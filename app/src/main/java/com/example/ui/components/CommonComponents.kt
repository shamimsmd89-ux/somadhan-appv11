package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.StarHalf
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entity.CategoryEntity
import com.example.data.entity.NotificationEntity
import com.example.data.entity.ProblemEntity
import com.example.data.entity.UserEntity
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
import com.example.ui.theme.SomadhanSurface
import com.example.ui.theme.SomadhanSurfaceVariant
import com.example.ui.theme.SomadhanTextHint
import com.example.ui.theme.SomadhanTextPrimary
import com.example.ui.theme.SomadhanTextSecondary
import com.example.ui.theme.SomadhanYellowVerified
import com.example.ui.theme.SomadhanYellowVerifiedBg
import com.example.util.DistanceUtil
import com.example.util.Formatters

@Composable
fun ReputationBadge(score: Double, modifier: Modifier = Modifier) {
    val (bgColor, icon) = when {
        score >= 80 -> SomadhanSuccessLight to Icons.Default.Star
        score >= 50 -> SomadhanInfoLight to Icons.Default.StarHalf
        else -> SomadhanOrangeLight to Icons.Default.StarBorder
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = "রেপুটেশন স্কোর", modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = DistanceUtil.toBengaliDigits(score.toInt().toString()),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SomadhanTopBar(
    title: String,
    currentUser: UserEntity?,
    unreadCount: Int,
    onNotificationClick: () -> Unit,
    onAdminClick: (() -> Unit)? = null
) {
    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = SomadhanTextPrimary
                )
                if (currentUser != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    RoleBadge(role = currentUser.role)
                }
            }
        },
        actions = {
            if (currentUser != null && currentUser.role != "ADMIN") {
                ReputationBadge(score = currentUser.reputationScore)
                Spacer(modifier = Modifier.width(4.dp))
            }

            if (currentUser?.role == "ADMIN" && onAdminClick != null) {
                IconButton(onClick = onAdminClick, modifier = Modifier.testTag("admin_button")) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = "অ্যাডমিন প্যানেল",
                        tint = SomadhanOrange
                    )
                }
            }

            IconButton(
                onClick = onNotificationClick,
                modifier = Modifier.testTag("notification_button")
            ) {
                BadgedBox(
                    badge = {
                        if (unreadCount > 0) {
                            Badge(
                                containerColor = SomadhanOrange,
                                contentColor = Color.White
                            ) {
                                Text(DistanceUtil.toBengaliDigits(unreadCount.toString()))
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = if (unreadCount > 0) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                        contentDescription = "বিজ্ঞপ্তি",
                        tint = SomadhanTextPrimary
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = SomadhanBg
        ),
        modifier = Modifier.border(width = 1.dp, color = SomadhanDivider)
    )
}

@Composable
fun RoleBadge(role: String) {
    val (label, bg, fg) = when (role) {
        "SOLVER" -> Triple("সমাধানকারী", SomadhanOrangeLight, SomadhanOrange)
        "ADMIN" -> Triple("অ্যাডমিন", SomadhanInfoLight, SomadhanInfo)
        else -> Triple("ব্যবহারকারী", SomadhanSuccessLight, SomadhanSuccess)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg
        )
    }
}

@Composable
fun SomadhanBottomNav(
    currentRoute: String,
    isSolver: Boolean = false,
    onNavigate: (String) -> Unit
) {
    NavigationBar(
        containerColor = SomadhanBg,
        modifier = Modifier.border(width = 1.dp, color = SomadhanDivider)
    ) {
        val items = if (isSolver) {
            listOf(
                Triple("home", "হোম", Icons.Default.Home),
                Triple("dashboard", "ড্যাশবোর্ড", Icons.Default.Dashboard),
                Triple("solver_all_posts", "সব পোস্ট", Icons.Default.ListAlt),
                Triple("messages", "বার্তা", Icons.Default.Message),
                Triple("profile", "প্রোফাইল", Icons.Default.Person)
            )
        } else {
            listOf(
                Triple("home", "হোম", Icons.Default.Home),
                Triple("dashboard", "ড্যাশবোর্ড", Icons.Default.Dashboard),
                Triple("messages", "বার্তা", Icons.Default.Message),
                Triple("profile", "প্রোফাইল", Icons.Default.Person)
            )
        }

        items.forEach { (route, label, icon) ->
            val selected = currentRoute == route
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(route) },
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = label
                    )
                },
                label = {
                    Text(
                        text = label,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        fontSize = if (isSolver) 11.sp else 12.sp
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = SomadhanOrange,
                    selectedTextColor = SomadhanOrange,
                    indicatorColor = SomadhanOrangeLight,
                    unselectedIconColor = SomadhanTextSecondary,
                    unselectedTextColor = SomadhanTextSecondary
                ),
                modifier = Modifier.testTag("nav_$route")
            )
        }
    }
}

@Composable
fun UserVerificationBadge(
    role: String = "USER",
    isKycVerified: Boolean = false,
    onKycClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    when (role) {
        "SOLVER" -> {
            if (isKycVerified) {
                // KYC সম্পন্ন সলভার: Green টিক মার্ক সহ Verified
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(SomadhanSuccessLight)
                        .then(if (onKycClick != null) Modifier.clickable { onKycClick() } else Modifier)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Verified Solver",
                        tint = SomadhanSuccess,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Verified",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanSuccess
                    )
                }
            } else {
                // KYC অসম্পূর্ণ সলভার: Yellow টিক মার্ক সহ KYC
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(SomadhanYellowVerifiedBg)
                        .then(if (onKycClick != null) Modifier.clickable { onKycClick() } else Modifier)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "KYC Pending Solver",
                        tint = SomadhanYellowVerified,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "KYC",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB45309)
                    )
                }
            }
        }
        else -> {
            // সাধারণ User একাউন্টে লেখা থাকবে না, শুধু Yellow টিক মার্ক
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "যাচাইকৃত ইউজার",
                tint = SomadhanYellowVerified,
                modifier = modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun YellowVerifiedBadge(
    role: String = "USER",
    isKycVerified: Boolean = false,
    onKycClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    UserVerificationBadge(role = role, isKycVerified = isKycVerified, onKycClick = onKycClick, modifier = modifier)
}

@Composable
fun StatusBadge(status: String) {
    val (text, bg, fg) = when (status) {
        "OPEN" -> Triple("উন্মুক্ত", SomadhanInfoLight, SomadhanInfo)
        "IN_PROGRESS" -> Triple("চলমান", SomadhanOrangeLight, SomadhanOrange)
        "COMPLETED" -> Triple("সম্পন্ন", SomadhanSuccessLight, SomadhanSuccess)
        "CANCELLED" -> Triple("বাতিল", SomadhanErrorLight, SomadhanError)
        "ACCEPTED" -> Triple("গৃহীত", SomadhanSuccessLight, SomadhanSuccess)
        "REJECTED" -> Triple("বাতিল", SomadhanErrorLight, SomadhanError)
        "PENDING" -> Triple("অপেক্ষমাণ", SomadhanSurfaceVariant, SomadhanTextSecondary)
        else -> Triple(status, SomadhanSurfaceVariant, SomadhanTextSecondary)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg
        )
    }
}

@Composable
fun UrgencyBadge(urgency: String) {
    val (bg, fg) = when (urgency) {
        "খুব জরুরি" -> Pair(SomadhanErrorLight, SomadhanError)
        "জরুরি" -> Pair(SomadhanOrangeLight, SomadhanOrange)
        else -> Pair(SomadhanSurfaceVariant, SomadhanTextSecondary)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = urgency,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = fg
        )
    }
}

@Composable
fun ProblemCard(
    problem: ProblemEntity,
    solverLat: Double? = null,
    solverLon: Double? = null,
    onUserClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SomadhanBg),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .border(1.dp, SomadhanDivider, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .testTag("problem_card_${problem.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Category Chip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(SomadhanOrangeLight)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = problem.categoryName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanOrange
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (problem.isPhysical) SomadhanSuccessLight else SomadhanInfoLight)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (problem.isPhysical) "ফিজিক্যাল" else "ভার্চুয়াল",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (problem.isPhysical) SomadhanSuccess else SomadhanInfo
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (problem.userName.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .then(
                                    if (onUserClick != null) {
                                        Modifier.clickable { onUserClick() }
                                    } else Modifier
                                )
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = problem.userName,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SomadhanTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    UrgencyBadge(urgency = problem.urgency)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = problem.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SomadhanTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = problem.description,
                fontSize = 13.sp,
                color = SomadhanTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Budget Range
                Column {
                    Text(
                        text = "বাজেট রেঞ্জ",
                        fontSize = 11.sp,
                        color = SomadhanTextHint
                    )
                    Text(
                        text = Formatters.formatTakaRange(problem.minBudget, problem.maxBudget),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanOrange
                    )
                }

                // Distance or Time
                Column(horizontalAlignment = Alignment.End) {
                    if (solverLat != null && solverLon != null && problem.isPhysical) {
                        val distance = DistanceUtil.calculateDistanceKm(
                            lat1 = solverLat,
                            lon1 = solverLon,
                            lat2 = problem.latitude,
                            lon2 = problem.longitude
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.DirectionsWalk,
                                contentDescription = null,
                                tint = SomadhanSuccess,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = DistanceUtil.formatDistance(distance),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanSuccess
                            )
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = SomadhanTextHint,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = problem.userAddress,
                                fontSize = 11.sp,
                                color = SomadhanTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = Formatters.formatTimeAgo(problem.createdAt),
                        fontSize = 10.sp,
                        color = SomadhanTextHint
                    )
                }
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    subtitle: String? = null,
    icon: ImageVector,
    iconColor: Color = SomadhanOrange,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SomadhanBg),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .border(1.dp, SomadhanDivider, RoundedCornerShape(12.dp))
            .padding(2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    color = SomadhanTextSecondary,
                    fontWeight = FontWeight.Medium
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(iconColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = SomadhanTextPrimary
            )

            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = SomadhanTextHint
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoleSwitchCategoryDialog(
    allCategories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "সমাধানকারী স্কিল বাছাই করুন",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = SomadhanTextPrimary
            )
        },
        text = {
            Column {
                Text(
                    text = "সমাধানকারী (Solver) হতে সর্বনিম্ন ১টি এবং সর্বোচ্চ ৩টি ক্যাটাগরি বাছাই করুন:",
                    fontSize = 13.sp,
                    color = SomadhanTextSecondary
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Selected chips display
                if (selectedIds.isNotEmpty()) {
                    Text(
                        text = "বাছাইকৃত ক্যাটাগরি (${DistanceUtil.toBengaliDigits(selectedIds.size.toString())}/৩):",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanOrange
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        selectedIds.forEach { id ->
                            val cat = allCategories.find { it.id == id }
                            if (cat != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(SomadhanOrange)
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = cat.nameBangla,
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "বাদ দিন",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { selectedIds = selectedIds - id }
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                LazyColumn(modifier = Modifier.height(240.dp)) {
                    items(allCategories) { category ->
                        val isSelected = selectedIds.contains(category.id)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) SomadhanOrangeLight else SomadhanCardBg)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) SomadhanOrange else SomadhanDivider,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    if (isSelected) {
                                        selectedIds = selectedIds - category.id
                                        errorMessage = null
                                    } else {
                                        if (selectedIds.size < 3) {
                                            selectedIds = selectedIds + category.id
                                            errorMessage = null
                                        } else {
                                            errorMessage = "সর্বোচ্চ ৩টি ক্যাটাগরি বাছাই করা যাবে।"
                                        }
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = CategoryIconHelper.getIcon(category.iconName),
                                contentDescription = null,
                                tint = if (isSelected) SomadhanOrange else SomadhanTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = category.nameBangla,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = SomadhanTextPrimary
                                )
                                Text(
                                    text = if (category.isPhysical) "ফিজিক্যাল কাজ" else "ভার্চুয়াল কাজ",
                                    fontSize = 11.sp,
                                    color = SomadhanTextHint
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = SomadhanOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorMessage ?: "",
                        fontSize = 12.sp,
                        color = SomadhanError
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedIds.isEmpty()) {
                        errorMessage = "কমপক্ষে ১টি ক্যাটাগরি বাছাই করুন।"
                    } else {
                        onConfirm(selectedIds.toList())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange)
            ) {
                Text("নিশ্চিত করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল", color = SomadhanTextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationBottomSheet(
    notifications: List<NotificationEntity>,
    onDismiss: () -> Unit,
    onMarkAllAsRead: () -> Unit,
    onNotificationClick: (targetType: String, targetId: String) -> Unit = { _, _ -> },
    onNotificationItemClick: ((NotificationEntity) -> Unit)? = null,
    onMarkAsRead: ((String) -> Unit)? = null
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SomadhanBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "সকল বিজ্ঞপ্তি (${DistanceUtil.toBengaliDigits(notifications.size.toString())})",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = SomadhanTextPrimary
                )

                if (notifications.any { !it.isRead }) {
                    TextButton(onClick = onMarkAllAsRead) {
                        Text(
                            text = "সব পড়া হয়েছে",
                            color = SomadhanOrange,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "আপনার কোনো নতুন বিজ্ঞপ্তি নেই।",
                        color = SomadhanTextHint,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.height(350.dp)) {
                    items(notifications, key = { it.id }) { notif ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (notif.isRead) SomadhanBg else SomadhanOrangeLight.copy(alpha = 0.4f)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .border(1.dp, SomadhanDivider, RoundedCornerShape(8.dp))
                                .clickable {
                                    onMarkAsRead?.invoke(notif.id)
                                    onDismiss()
                                    if (onNotificationItemClick != null) {
                                        onNotificationItemClick(notif)
                                    } else {
                                        val resolvedTargetId = notif.relatedProblemId?.takeIf { it.isNotBlank() }
                                            ?: notif.targetId
                                            ?: ""
                                        onNotificationClick(notif.targetType, resolvedTargetId)
                                    }
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = notif.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = SomadhanTextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = Formatters.formatTimeAgo(notif.timestamp),
                                        fontSize = 10.sp,
                                        color = SomadhanTextHint
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = notif.message,
                                    fontSize = 12.sp,
                                    color = SomadhanTextSecondary,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Universal safe router for all platform notifications.
 * Prevents non-problem IDs (such as user IDs or invalid keys) from breaking the problem detail view.
 */
fun handleSomadhanNotification(
    notif: NotificationEntity,
    onNavigate: (String) -> Unit,
    onProblemClick: ((String) -> Unit)? = null,
    onChatClick: ((String) -> Unit)? = null
) {
    val cleanType = notif.targetType.trim().lowercase()
    val probId = notif.relatedProblemId?.takeIf { it.isNotBlank() }
        ?: notif.targetId?.takeIf { it.startsWith("PROB") }
        ?: ""

    when {
        cleanType == "kyc" -> onNavigate(com.example.ui.navigation.Screen.SolverKyc.route)
        cleanType == "balance" || cleanType == "withdrawal" || cleanType == "payment" -> onNavigate(com.example.ui.navigation.Screen.SolverBalanceWithdraw.route)
        cleanType == "role" || cleanType == "profile" -> onNavigate(com.example.ui.navigation.Screen.Profile.route)
        cleanType == "solver_skills" || cleanType == "category" || cleanType == "skills" -> onNavigate(com.example.ui.navigation.Screen.SolverSkills.route)
        cleanType == "chat" || cleanType == "message" -> {
            if (probId.isNotBlank()) {
                if (onChatClick != null) {
                    onChatClick(probId)
                } else {
                    onNavigate(com.example.ui.navigation.Screen.Chat.createRoute(probId))
                }
            } else {
                onNavigate(com.example.ui.navigation.Screen.Messages.route)
            }
        }
        cleanType == "problem" || cleanType == "bid" || cleanType == "post" || probId.isNotBlank() -> {
            val finalProbId = probId.ifBlank {
                notif.targetId?.takeIf { !it.startsWith("USR_") && !it.startsWith("NOTIF_") } ?: ""
            }
            if (finalProbId.isNotBlank()) {
                if (onProblemClick != null) {
                    onProblemClick(finalProbId)
                } else {
                    onNavigate(com.example.ui.navigation.Screen.ProblemDetail.createRoute(finalProbId))
                }
            } else {
                onNavigate(com.example.ui.navigation.Screen.Home.route)
            }
        }
        else -> {
            if (probId.isNotBlank()) {
                if (onProblemClick != null) {
                    onProblemClick(probId)
                } else {
                    onNavigate(com.example.ui.navigation.Screen.ProblemDetail.createRoute(probId))
                }
            } else {
                onNavigate(com.example.ui.navigation.Screen.Home.route)
            }
        }
    }
}

/**
 * Reusable Pull-to-Refresh container with consistent SomadhanOrange indicator styling.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SomadhanPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = state,
        modifier = modifier,
        indicator = {
            Indicator(
                modifier = Modifier.align(Alignment.TopCenter),
                isRefreshing = isRefreshing,
                containerColor = SomadhanSurface,
                color = SomadhanOrange,
                state = state
            )
        }
    ) {
        content()
    }
}

@Composable
fun SomadhanActionBanner(message: String?, onDismiss: () -> Unit) {
    LaunchedEffect(message) {
        if (message != null) {
            delay(3000)
            onDismiss()
        }
    }
    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 8.dp, start = 12.dp, end = 12.dp)
    ) {
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = SomadhanTextPrimary),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SomadhanSuccess, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(message ?: "", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

