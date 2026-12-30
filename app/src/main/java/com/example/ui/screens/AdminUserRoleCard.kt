package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ADMIN_ASSIGNABLE_ROLES
import com.example.data.UserProfile
import com.example.data.roleDisplayLabel
import com.example.ui.components.NenowaCard
import com.example.ui.components.NenowaPillBadge
import com.example.ui.theme.AdminAccent
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaRose
import com.example.viewmodel.NenowaViewModel

@Composable
internal fun AdminUsersHeaderCard(
    totalUsers: Int,
    suspendedCount: Int,
    verifiedCount: Int
) {
    val extras = LocalNenowaColors.current
    NenowaCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = AdminAccent)
                Text("User Roles & Access", style = MaterialTheme.typography.titleMedium, color = extras.text)
            }
            Text(
                text = "Roles are hidden from public profiles and managed exclusively by administrators.",
                style = MaterialTheme.typography.bodySmall,
                color = extras.dim
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NenowaPillBadge("$totalUsers total", AdminAccent)
                NenowaPillBadge("$verifiedCount verified", NenowaEmerald)
                if (suspendedCount > 0) {
                    NenowaPillBadge("$suspendedCount suspended", NenowaRose)
                }
            }
        }
    }
}

@Composable
internal fun AdminUserRoleCard(
    user: UserProfile,
    vm: NenowaViewModel
) {
    val extras = LocalNenowaColors.current
    var showRoleEditor by remember(user.uid) { mutableStateOf(false) }

    NenowaCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = user.displayName.ifBlank { "Unnamed user" },
                            style = MaterialTheme.typography.titleSmall,
                            color = extras.text,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (user.suspended) {
                            NenowaPillBadge("Suspended", NenowaRose)
                        }
                    }
                    Text("@${user.username}", style = MaterialTheme.typography.bodySmall, color = extras.dim)
                    NenowaPillBadge(
                        label = roleDisplayLabel(user.role),
                        color = if (user.role in setOf("admin", "super_admin", "moderator")) AdminAccent else extras.accent
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showRoleEditor = !showRoleEditor },
                        modifier = Modifier.testTag("admin_edit_role_${user.uid}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit role",
                            tint = if (showRoleEditor) AdminAccent else extras.dim
                        )
                    }
                    IconButton(
                        onClick = { vm.adminUpdateUser(user, !user.verified, user.suspended, user.role) },
                        modifier = Modifier.testTag("admin_toggle_verified_${user.uid}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "Toggle verified",
                            tint = if (user.verified) NenowaEmerald else extras.dim
                        )
                    }
                    IconButton(
                        onClick = { vm.adminUpdateUser(user, user.verified, !user.suspended, user.role) },
                        modifier = Modifier.testTag("admin_toggle_suspend_${user.uid}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Block,
                            contentDescription = "Toggle suspend",
                            tint = if (user.suspended) NenowaRose else extras.dim
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showRoleEditor) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = extras.line)
                    Text(
                        text = "Assign Role",
                        style = MaterialTheme.typography.labelLarge,
                        color = extras.text
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ADMIN_ASSIGNABLE_ROLES, key = { it.first }) { (roleKey, roleLabel) ->
                            val isSelected = user.role == roleKey
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (!isSelected) {
                                        vm.adminUpdateUser(user, user.verified, user.suspended, roleKey)
                                    }
                                    showRoleEditor = false
                                },
                                label = { Text(roleLabel) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("admin_assign_role_${user.uid}_$roleKey")
                            )
                        }
                    }
                }
            }
        }
    }
}
