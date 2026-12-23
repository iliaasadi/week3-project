package com.mse.expensesplit.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupScreen(groupId: String) {
    val group = GroupStore.groupById(groupId)

    Scaffold(topBar = { TopAppBar(title = { Text(group?.name ?: "گروه") }) }) { padding ->
        if (group == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("گروه پیدا نشد.")
            }
        } else {
            val total = group.expenses.sumOf { it.amount }
            Column(
                modifier = Modifier.fillMaxSize()
                    .padding(padding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacingLg)
            ) {
                GroupMembers(group)
                HorizontalDivider()
                ExpenseEditor(group, total)
                HorizontalDivider()
                GroupReceipt(group, total)
            }
        }
    }
}

@Composable
private fun GroupMembers(group: Group) {
    var showDialog by rememberSaveable(group.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacingSm)) {
        Text("اعضای گروه", style = MaterialTheme.typography.titleLarge)
        if (group.members.isEmpty()) {
            Text("هنوز عضوی اضافه نشده است.")
        } else {
            Text(group.members.joinToString("، ") { it.name })
        }
        SecondaryButton("افزودن عضو", onClick = { showDialog = true })
    }
    if (showDialog) {
        AddMemberDialog(
            onDismiss = { showDialog = false },
            onAdd = { name ->
                GroupStore.addMember(group.id, name)
                showDialog = false
            }
        )
    }
}

@Composable
private fun AddMemberDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("افزودن عضو") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacingXs)) {
                TextInput("نام عضو", name, onValueChange = { name = it })
                if (submitted && name.isBlank()) FieldError("نام عضو را وارد کنید.")
            }
        },
        confirmButton = {
            PrimaryButton("افزودن", onClick = {
                submitted = true
                if (name.isNotBlank()) onAdd(name.trim())
            })
        },
        dismissButton = { SecondaryButton("انصراف", onClick = onDismiss) }
    )
}

@Composable
private fun ExpenseEditor(group: Group, total: Long) {
    var title by rememberSaveable(group.id) { mutableStateOf("") }
    var amountText by rememberSaveable(group.id) { mutableStateOf("") }
    var payerId by rememberSaveable(group.id) { mutableStateOf<String?>(null) }
    var participantIds by rememberSaveable(group.id) { mutableStateOf(arrayListOf<String>()) }
    var submitted by rememberSaveable(group.id) { mutableStateOf(false) }

    val amount = amountText.toLongOrNull()?.takeIf { it > 0 }
    val amountError = when {
        amount == null -> "مبلغ باید یک عدد صحیح مثبت در محدوده مجاز باشد."
        amount > Long.MAX_VALUE - total -> "جمع هزینه‌ها از محدوده مجاز بیشتر می‌شود."
        else -> null
    }
    val payer = group.members.firstOrNull { it.id == payerId }
    val participants = group.members.filter { it.id in participantIds }
    val hasDuplicateNames = group.members.map { it.name }.toSet().size != group.members.size
    val payerOptions = group.members.mapIndexed { index, member ->
        val label = if (hasDuplicateNames) "${index + 1}. ${member.name}" else member.name
        label to member.id
    }.toMap()
    val selectedPayer = payerOptions.entries.firstOrNull { it.value == payerId }?.key

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacingMd)) {
        Text("ثبت هزینه", style = MaterialTheme.typography.titleLarge)
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacingXs)) {
            TextInput("عنوان هزینه", title, onValueChange = { title = it })
            if (submitted && title.isBlank()) FieldError("عنوان هزینه را وارد کنید.")
        }
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacingXs)) {
            NumberInput("مبلغ (تومان)", amountText, onValueChange = { amountText = it })
            if (submitted && amountError != null) FieldError(amountError)
        }
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacingXs)) {
            SelectInput(
                label = "پرداخت‌کننده",
                options = payerOptions.keys.toList(),
                selectedOption = selectedPayer,
                onOptionSelected = { payerId = payerOptions[it] },
                enabled = payerOptions.isNotEmpty()
            )
            if (submitted && payer == null) FieldError("پرداخت‌کننده را انتخاب کنید.")
        }
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacingXs)) {
            Text("افراد سهیم", style = MaterialTheme.typography.titleMedium)
            if (group.members.isEmpty()) Text("برای انتخاب افراد، ابتدا عضو اضافه کنید.")
            group.members.forEach { member ->
                val selected = member.id in participantIds
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .toggleable(value = selected, role = Role.Checkbox, onValueChange = { include ->
                            participantIds = ArrayList(
                                if (include) participantIds + member.id else participantIds - member.id
                            )
                        })
                        .padding(vertical = Dimens.spacingSm),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacingSm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = selected, onCheckedChange = null)
                    Text(member.name)
                }
            }
            if (submitted && participants.isEmpty()) FieldError("حداقل یک نفر را انتخاب کنید.")
        }
        PrimaryButton(
            text = "ثبت",
            onClick = {
                submitted = true
                if (title.isNotBlank() && amountError == null && amount != null &&
                    payer != null && participants.isNotEmpty()
                ) {
                    GroupStore.addExpense(
                        group.id,
                        Expense(
                            title = title.trim(),
                            amount = amount,
                            paidById = payer.id,
                            participantIds = participants.map { it.id }
                        )
                    )
                    title = ""
                    amountText = ""
                    payerId = null
                    participantIds = arrayListOf()
                    submitted = false
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun FieldError(message: String) {
    Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun GroupReceipt(group: Group, total: Long) {
    val numbers = NumberFormat.getIntegerInstance(Locale.forLanguageTag("fa-IR"))
    val names = group.members.associate { it.id to it.name }

    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(Dimens.spacingMd),
            verticalArrangement = Arrangement.spacedBy(Dimens.spacingSm)
        ) {
            Text("رسید گروه", style = MaterialTheme.typography.titleLarge)
            if (group.expenses.isEmpty()) {
                Text("هنوز هزینه‌ای ثبت نشده است.")
            } else {
                group.expenses.forEach { expense ->
                    Text("${expense.title} • ${numbers.format(expense.amount)} تومان")
                    names[expense.paidById]?.let { Text("پرداخت‌کننده: $it") }
                }
            }
            Text("جمع هزینه‌ها: ${numbers.format(total)} تومان", style = MaterialTheme.typography.titleMedium)
            if (group.expenses.isNotEmpty()) {
                HorizontalDivider()
                val transfers = SettlementCalculator.calculateTransfers(group.members, group.expenses)
                if (transfers.isEmpty()) {
                    Text("بدهی برای تسویه وجود ندارد.")
                } else {
                    transfers.forEach { transfer ->
                        val from = names.getValue(transfer.fromId)
                        val to = names.getValue(transfer.toId)
                        Text("$from به $to ${numbers.format(transfer.amount)} تومان بدهد.")
                    }
                }
            }
        }
    }
}
