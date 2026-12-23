package com.mse.expensesplit.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import com.mse.expensesplit.data.Expense
import com.mse.expensesplit.data.Group
import com.mse.expensesplit.data.GroupStore
import com.mse.expensesplit.data.SettlementCalculator
import com.mse.expensesplit.ui.components.NumberInput
import com.mse.expensesplit.ui.components.PrimaryButton
import com.mse.expensesplit.ui.components.SecondaryButton
import com.mse.expensesplit.ui.components.SelectInput
import com.mse.expensesplit.ui.components.TextInput
import com.mse.expensesplit.ui.theme.Dimens
import java.text.NumberFormat
import java.util.Locale

@Composable
fun GroupScreen(groupId: String, onBack: () -> Unit, onAddExpense: () -> Unit) {
    val group = GroupStore.groupById(groupId)
    ExpensePage(
        title = "Receipt",
        onBack = onBack,
        action = if (group == null) null else ({
            PrimaryButton("Add expense", onAddExpense, Modifier.fillMaxWidth())
        })
    ) {
        if (group == null) Text("Group not found.") else GroupReceipt(group)
    }
}

@Composable
fun AddExpenseScreen(groupId: String, onBack: () -> Unit, onSaved: () -> Unit) {
    val group = GroupStore.groupById(groupId)
    if (group == null) {
        ExpensePage("Add expense", onBack) { Text("Group not found.") }
        return
    }

    var title by rememberSaveable(groupId) { mutableStateOf("") }
    var amountText by rememberSaveable(groupId) { mutableStateOf("") }
    var payerId by rememberSaveable(groupId) { mutableStateOf<String?>(null) }
    var participantIds by rememberSaveable(groupId) { mutableStateOf(arrayListOf<String>()) }
    var submitted by rememberSaveable(groupId) { mutableStateOf(false) }
    var memberName by rememberSaveable(groupId) { mutableStateOf("") }
    var memberSubmitted by rememberSaveable(groupId) { mutableStateOf(false) }

    val total = group.expenses.sumOf { it.amount }
    val amount = amountText.toLongOrNull()
    val amountError = when {
        amountText.isEmpty() -> "Enter a whole amount greater than zero."
        amount == null -> "This amount is too large."
        amount <= 0L -> "Enter a whole amount greater than zero."
        amount > Long.MAX_VALUE - total -> "The total amount is too large."
        else -> null
    }
    val payer = group.members.firstOrNull { it.id == payerId }
    val participants = group.members.filter { it.id in participantIds }
    val duplicateNames = group.members.groupingBy { it.name }.eachCount().filterValues { it > 1 }
    val payerOptions = group.members.mapIndexed { index, member ->
        val label = if (duplicateNames.isEmpty()) member.name else "${index + 1}. ${member.name}"
        label to member.id
    }.toMap()
    val selectedPayer = payerOptions.entries.firstOrNull { it.value == payerId }?.key

    ExpensePage(
        title = "Add expense",
        onBack = onBack,
        action = {
            PrimaryButton(
                text = "Save expense",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    submitted = true
                    if (title.isNotBlank() && amountError == null && amount != null &&
                        payer != null && participants.isNotEmpty()
                    ) {
                        GroupStore.addExpense(
                            groupId,
                            Expense(
                                title = title.trim(),
                                amount = amount,
                                paidById = payer.id,
                                participantIds = participants.map { it.id }
                            )
                        )
                        onSaved()
                    }
                }
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacingSm)) {
            Text(group.name, style = MaterialTheme.typography.titleMedium)
            ExpenseField(if (submitted && title.isBlank()) "Enter an expense title." else null) {
                TextInput("Expense title", title, onValueChange = { title = it })
            }
            ExpenseField(if (submitted) amountError else null) {
                NumberInput("Amount (tomans)", amountText, onValueChange = { amountText = it })
            }
            ExpenseField(if (submitted && payer == null) "Select who paid." else null) {
                SelectInput(
                    label = "Payer",
                    options = payerOptions.keys.toList(),
                    selectedOption = selectedPayer,
                    onOptionSelected = { payerId = payerOptions[it] },
                    enabled = payerOptions.isNotEmpty()
                )
            }

            val participantsError = submitted && participants.isEmpty()
            Column(Modifier.padding(top = Dimens.spacingXs)) {
                Text("Split among", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Split equally among selected members.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = Dimens.spacingXs)
                )
                group.members.forEach { member ->
                    val checked = member.id in participantIds
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = Dimens.ButtonHeight)
                            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { include ->
                                participantIds = ArrayList(
                                    if (include) participantIds + member.id else participantIds - member.id
                                )
                            }),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacingMd),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val colors = MaterialTheme.colorScheme
                        Checkbox(
                            checked = checked,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(
                                uncheckedColor = if (participantsError) colors.error else colors.onSurfaceVariant
                            )
                        )
                        Text(member.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (participantsError) FieldError("Select at least one participant.")
            }

            val memberError = if (memberSubmitted && memberName.isBlank()) {
                "Enter a name to add a member."
            } else {
                null
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Dimens.spacingSm),
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacingSm),
                verticalAlignment = Alignment.Top
            ) {
                Column(Modifier.weight(1f)) {
                    ExpenseField(memberError) {
                        TextInput("Member name", memberName, onValueChange = { memberName = it })
                    }
                }
                SecondaryButton(
                    text = "Add member",
                    modifier = Modifier.padding(top = Dimens.spacingSm),
                    onClick = {
                        memberSubmitted = true
                        if (memberName.isNotBlank()) {
                            GroupStore.addMember(groupId, memberName.trim())
                            memberName = ""
                            memberSubmitted = false
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ExpenseField(error: String?, content: @Composable () -> Unit) {
    if (error == null) {
        content()
    } else {
        val colors = MaterialTheme.colorScheme
        MaterialTheme(
            colorScheme = colors.copy(
                primary = colors.error,
                outline = colors.error,
                onSurfaceVariant = colors.error
            ),
            content = content
        )
        FieldError(error, Modifier.padding(start = Dimens.spacingMd, top = Dimens.spacingXs))
    }
}

@Composable
private fun FieldError(message: String, modifier: Modifier = Modifier) {
    Text(
        message,
        modifier = modifier,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpensePage(
    title: String,
    onBack: () -> Unit,
    action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        containerColor = colors.surface,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        },
        bottomBar = {
            if (action != null) {
                Surface(color = colors.surface) {
                    Column(
                        Modifier.fillMaxWidth().navigationBarsPadding().imePadding()
                            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.spacingSm)
                    ) { action() }
                }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
                .verticalScroll(rememberScrollState()).padding(Dimens.ScreenPadding)
        ) { content() }
    }
}

@Composable
private fun GroupReceipt(group: Group) {
    val total = group.expenses.sumOf { it.amount }
    val names = group.members.associate { it.id to it.name }
    val transfers = SettlementCalculator.calculateTransfers(group.members, group.expenses)
    val colors = MaterialTheme.colorScheme
    val styles = MaterialTheme.typography

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacingLg)) {
        Surface(
            color = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer,
            shape = RoundedCornerShape(Dimens.CornerRadius)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(Dimens.spacingMd),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacingXs)
            ) {
                Text(group.name, style = styles.titleMedium)
                Text("Total spent", style = styles.bodyMedium)
                Text(tomans(total), style = styles.titleLarge)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing)) {
            Text("Expenses", style = styles.titleMedium)
            if (group.expenses.isEmpty()) Text("No expenses yet.", style = styles.bodyMedium)
            group.expenses.forEach { expense ->
                val count = expense.participantIds.size
                val participants = if (count == 1) "1 participant" else "$count participants"
                ReceiptRow(
                    title = expense.title,
                    subtitle = "Paid by ${names.getValue(expense.paidById)} · $participants",
                    amount = tomans(expense.amount),
                    amountColor = colors.onSurfaceVariant
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing)) {
            Text("Who pays whom", style = styles.titleMedium)
            Text("Payments that settle all balances.", style = styles.bodyMedium)
            if (transfers.isEmpty()) Text("There are no payments to settle.", style = styles.bodyMedium)
            transfers.forEach { transfer ->
                ReceiptRow(
                    title = "${names.getValue(transfer.fromId)} pays ${names.getValue(transfer.toId)}",
                    amount = tomans(transfer.amount),
                    amountColor = colors.primary
                )
            }
        }
    }
}

@Composable
private fun ReceiptRow(title: String, amount: String, amountColor: Color, subtitle: String? = null) {
    val colors = MaterialTheme.colorScheme
    val styles = MaterialTheme.typography
    Surface(color = colors.surfaceVariant, shape = RoundedCornerShape(Dimens.CornerRadius)) {
        Row(
            Modifier.fillMaxWidth().padding(Dimens.spacingSm),
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacingSm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = if (subtitle == null) styles.bodyLarge else styles.titleMedium)
                if (subtitle != null) {
                    Text(subtitle, style = styles.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            Text(amount, Modifier.weight(0.65f), color = amountColor,
                style = styles.bodyMedium, textAlign = TextAlign.End)
        }
    }
}

private fun tomans(amount: Long) = "${NumberFormat.getIntegerInstance(Locale.US).format(amount)} tomans"
