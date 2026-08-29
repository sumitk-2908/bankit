package `in`.bankit.core.database

import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory
import `in`.bankit.core.model.AccountType
import `in`.bankit.core.model.BalanceSnapshot
import `in`.bankit.core.model.Budget
import `in`.bankit.core.model.BudgetPeriod
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.CategoryType
import `in`.bankit.core.model.ConflictResolutionChoice
import `in`.bankit.core.model.ConflictStatus
import `in`.bankit.core.model.ConflictType
import `in`.bankit.core.model.ConsentArtifact
import `in`.bankit.core.model.ConsentStatus
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.DeviceTrustState
import `in`.bankit.core.model.FetchType
import `in`.bankit.core.model.FrequencyUnit
import `in`.bankit.core.model.Goal
import `in`.bankit.core.model.GoalStatus
import `in`.bankit.core.model.LegDirection
import `in`.bankit.core.model.Merchant
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.SyncChange
import `in`.bankit.core.model.SyncConflict
import `in`.bankit.core.model.SyncDevice
import `in`.bankit.core.model.SyncOperationType
import `in`.bankit.core.model.SyncTombstone
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionLeg
import `in`.bankit.core.model.TransactionLink
import `in`.bankit.core.model.TransactionLinkType
import `in`.bankit.core.model.TransactionSplit
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.model.TransactionType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true }

fun AccountEntity.toDomain(): Account =
    Account(
        id = id,
        name = name,
        type = AccountType.valueOf(type),
        category = AccountCategory.valueOf(category),
        currency = CurrencyCode.of(currency),
        openingBalance = Money(openingBalanceMinor, CurrencyCode.of(currency)),
        currentBalance = Money(currentBalanceMinor, CurrencyCode.of(currency)),
        isArchived = isArchived,
        institutionName = institutionName,
        colorHex = colorHex,
    )

fun Account.toEntity(): AccountEntity =
    AccountEntity(
        id = id,
        name = name,
        type = type.name,
        category = category.name,
        currency = currency.value,
        openingBalanceMinor = openingBalance.minorUnits,
        currentBalanceMinor = currentBalance.minorUnits,
        isArchived = isArchived,
        institutionName = institutionName,
        colorHex = colorHex,
    )

fun CategoryEntity.toDomain(): Category =
    Category(
        id = id,
        name = name,
        type = CategoryType.valueOf(type),
        icon = icon,
        colorHex = colorHex,
        isSystem = isSystem,
        parentCategoryId = parentCategoryId,
    )

fun Category.toEntity(): CategoryEntity =
    CategoryEntity(
        id = id,
        name = name,
        type = type.name,
        icon = icon,
        colorHex = colorHex,
        isSystem = isSystem,
        parentCategoryId = parentCategoryId,
    )

fun MerchantEntity.toDomain(): Merchant =
    Merchant(
        id = id,
        canonicalName = canonicalName,
        defaultCategoryId = defaultCategoryId,
    )

fun Merchant.toEntity(): MerchantEntity =
    MerchantEntity(
        id = id,
        canonicalName = canonicalName,
        defaultCategoryId = defaultCategoryId,
    )

fun TransactionWithDetails.toDomain(): Transaction =
    Transaction(
        id = transaction.id,
        timestampEpochMillis = transaction.timestampEpochMillis,
        description = transaction.description,
        amount = Money(transaction.amountMinor, CurrencyCode.of(transaction.currency)),
        type = TransactionType.valueOf(transaction.type),
        status = TransactionStatus.valueOf(transaction.status),
        categoryId = transaction.categoryId,
        merchantId = transaction.merchantId,
        notes = transaction.notes,
        legs =
            legs.map { leg ->
                TransactionLeg(
                    id = leg.id,
                    transactionId = leg.transactionId,
                    accountId = leg.accountId,
                    amount = Money(leg.amountMinor, CurrencyCode.of(leg.currency)),
                    direction = LegDirection.valueOf(leg.direction),
                )
            },
        splits =
            splits.map { split ->
                TransactionSplit(
                    id = split.id,
                    transactionId = split.transactionId,
                    amount = Money(split.amountMinor, CurrencyCode.of(split.currency)),
                    categoryId = split.categoryId,
                    merchantId = split.merchantId,
                    notes = split.notes,
                    goalId = split.goalId,
                )
            },
        links =
            links.map { link ->
                TransactionLink(
                    id = link.id,
                    sourceTransactionId = link.sourceTransactionId,
                    targetTransactionId = link.targetTransactionId,
                    linkType = TransactionLinkType.valueOf(link.linkType),
                )
            },
    )

fun Transaction.toEntity(): TransactionEntity =
    TransactionEntity(
        id = id,
        timestampEpochMillis = timestampEpochMillis,
        description = description,
        amountMinor = amount.minorUnits,
        currency = amount.currency.value,
        type = type.name,
        status = status.name,
        categoryId = categoryId,
        merchantId = merchantId,
        notes = notes,
    )

fun TransactionLeg.toEntity(): TransactionLegEntity =
    TransactionLegEntity(
        id = id,
        transactionId = transactionId,
        accountId = accountId,
        amountMinor = amount.minorUnits,
        currency = amount.currency.value,
        direction = direction.name,
    )

fun TransactionSplit.toEntity(): TransactionSplitEntity =
    TransactionSplitEntity(
        id = id,
        transactionId = transactionId,
        amountMinor = amount.minorUnits,
        currency = amount.currency.value,
        categoryId = categoryId,
        merchantId = merchantId,
        notes = notes,
        goalId = goalId,
    )

fun TransactionLink.toEntity(): TransactionLinkEntity =
    TransactionLinkEntity(
        id = id,
        sourceTransactionId = sourceTransactionId,
        targetTransactionId = targetTransactionId,
        linkType = linkType.name,
    )

fun BudgetEntity.toDomain(): Budget {
    val catIds: List<String> =
        if (categoryIdsJson.isNotBlank()) {
            runCatching { json.decodeFromString<List<String>>(categoryIdsJson) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
    val accIds: List<String> =
        if (accountIdsJson.isNotBlank()) {
            runCatching { json.decodeFromString<List<String>>(accountIdsJson) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
    return Budget(
        id = id,
        name = name,
        amount = Money(amountMinor, CurrencyCode.of(currency)),
        period = BudgetPeriod.valueOf(period),
        categoryIds = catIds,
        accountIds = accIds,
        startDateEpochMillis = startDateEpochMillis,
        endDateEpochMillis = endDateEpochMillis,
        rolloverEnabled = rolloverEnabled,
    )
}

fun Budget.toEntity(): BudgetEntity =
    BudgetEntity(
        id = id,
        name = name,
        amountMinor = amount.minorUnits,
        currency = amount.currency.value,
        period = period.name,
        categoryIdsJson = json.encodeToString(categoryIds),
        accountIdsJson = json.encodeToString(accountIds),
        startDateEpochMillis = startDateEpochMillis,
        endDateEpochMillis = endDateEpochMillis,
        rolloverEnabled = rolloverEnabled,
    )

fun GoalEntity.toDomain(): Goal =
    Goal(
        id = id,
        name = name,
        targetAmount = Money(targetAmountMinor, CurrencyCode.of(currency)),
        currentAmount = Money(currentAmountMinor, CurrencyCode.of(currency)),
        targetDateEpochMillis = targetDateEpochMillis,
        linkedAccountId = linkedAccountId,
        linkedCategoryId = linkedCategoryId,
        status = GoalStatus.valueOf(status),
        notes = notes,
    )

fun Goal.toEntity(): GoalEntity =
    GoalEntity(
        id = id,
        name = name,
        targetAmountMinor = targetAmount.minorUnits,
        currentAmountMinor = currentAmount.minorUnits,
        currency = targetAmount.currency.value,
        targetDateEpochMillis = targetDateEpochMillis,
        linkedAccountId = linkedAccountId,
        linkedCategoryId = linkedCategoryId,
        status = status.name,
        notes = notes,
    )

fun BalanceSnapshotEntity.toDomain(): BalanceSnapshot =
    BalanceSnapshot(
        id = id,
        accountId = accountId,
        timestampEpochMillis = timestampEpochMillis,
        balance = Money(balanceMinor, CurrencyCode.of(currency)),
        notes = notes,
        source = source,
    )

fun BalanceSnapshot.toEntity(): BalanceSnapshotEntity =
    BalanceSnapshotEntity(
        id = id,
        accountId = accountId,
        timestampEpochMillis = timestampEpochMillis,
        balanceMinor = balance.minorUnits,
        currency = balance.currency.value,
        notes = notes,
        source = source,
    )

fun ImportSourceEntity.toDomain(): `in`.bankit.core.model.ImportSource =
    `in`.bankit.core.model.ImportSource(
        id = id,
        name = name,
        type =
            `in`.bankit.core.model.ImportSourceType
                .valueOf(type),
        institutionName = institutionName,
        accountNumberMasked = accountNumberMasked,
        configJson = configJson,
        isEnabled = isEnabled,
        createdAtEpochMillis = createdAtEpochMillis,
    )

fun `in`.bankit.core.model.ImportSource.toEntity(): ImportSourceEntity =
    ImportSourceEntity(
        id = id,
        name = name,
        type = type.name,
        institutionName = institutionName,
        accountNumberMasked = accountNumberMasked,
        configJson = configJson,
        isEnabled = isEnabled,
        createdAtEpochMillis = createdAtEpochMillis,
    )

fun ImportSessionEntity.toDomain(): `in`.bankit.core.model.ImportSession =
    `in`.bankit.core.model.ImportSession(
        id = id,
        sourceId = sourceId,
        startedAtEpochMillis = startedAtEpochMillis,
        completedAtEpochMillis = completedAtEpochMillis,
        status =
            `in`.bankit.core.model.ImportSessionStatus
                .valueOf(status),
        fileHash = fileHash,
        totalRecords = totalRecords,
        importedCount = importedCount,
        duplicateCount = duplicateCount,
        errorCount = errorCount,
        parserVersion = parserVersion,
        errorMessage = errorMessage,
    )

fun `in`.bankit.core.model.ImportSession.toEntity(): ImportSessionEntity =
    ImportSessionEntity(
        id = id,
        sourceId = sourceId,
        startedAtEpochMillis = startedAtEpochMillis,
        completedAtEpochMillis = completedAtEpochMillis,
        status = status.name,
        fileHash = fileHash,
        totalRecords = totalRecords,
        importedCount = importedCount,
        duplicateCount = duplicateCount,
        errorCount = errorCount,
        parserVersion = parserVersion,
        errorMessage = errorMessage,
    )

fun RawRecordEntity.toDomain(): `in`.bankit.core.model.RawRecord =
    `in`.bankit.core.model.RawRecord(
        id = id,
        sessionId = sessionId,
        sourceType =
            `in`.bankit.core.model.ImportSourceType
                .valueOf(sourceType),
        sourceReference = sourceReference,
        rawPayload = rawPayload,
        parserVersion = parserVersion,
        fingerprint = fingerprint,
        timestampEpochMillis = timestampEpochMillis,
    )

fun `in`.bankit.core.model.RawRecord.toEntity(): RawRecordEntity =
    RawRecordEntity(
        id = id,
        sessionId = sessionId,
        sourceType = sourceType.name,
        sourceReference = sourceReference,
        rawPayload = rawPayload,
        parserVersion = parserVersion,
        fingerprint = fingerprint,
        timestampEpochMillis = timestampEpochMillis,
    )

fun ImportRecordEntity.toDomain(): `in`.bankit.core.model.ImportRecord =
    `in`.bankit.core.model.ImportRecord(
        id = id,
        sessionId = sessionId,
        rawRecordId = rawRecordId,
        canonicalTransactionId = canonicalTransactionId,
        status =
            `in`.bankit.core.model.ImportRecordStatus
                .valueOf(status),
        matchReason = matchReason,
        matchScore = matchScore,
        fingerprint = fingerprint,
    )

fun `in`.bankit.core.model.ImportRecord.toEntity(): ImportRecordEntity =
    ImportRecordEntity(
        id = id,
        sessionId = sessionId,
        rawRecordId = rawRecordId,
        canonicalTransactionId = canonicalTransactionId,
        status = status.name,
        matchReason = matchReason,
        matchScore = matchScore,
        fingerprint = fingerprint,
    )

fun RuleEntity.toDomain(): `in`.bankit.core.model.Rule {
    val conds: List<`in`.bankit.core.model.RuleCondition> =
        if (conditionsJson.isNotBlank()) {
            runCatching { json.decodeFromString<List<`in`.bankit.core.model.RuleCondition>>(conditionsJson) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
    val acts: List<`in`.bankit.core.model.RuleAction> =
        if (actionsJson.isNotBlank()) {
            runCatching { json.decodeFromString<List<`in`.bankit.core.model.RuleAction>>(actionsJson) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
    return `in`.bankit.core.model.Rule(
        id = id,
        name = name,
        priority = priority,
        isEnabled = isEnabled,
        conditions = conds,
        actions = acts,
    )
}

fun `in`.bankit.core.model.Rule.toEntity(): RuleEntity =
    RuleEntity(
        id = id,
        name = name,
        priority = priority,
        isEnabled = isEnabled,
        conditionsJson = json.encodeToString(conditions),
        actionsJson = json.encodeToString(actions),
    )

fun RecurringSeriesEntity.toDomain(): `in`.bankit.core.model.RecurringSeries =
    `in`.bankit.core.model.RecurringSeries(
        id = id,
        name = name,
        cadence =
            `in`.bankit.core.model.Cadence
                .valueOf(cadence),
        expectedAmount = Money(expectedAmountMinor, CurrencyCode.of(currency)),
        toleranceDays = toleranceDays,
        toleranceMinor = toleranceMinor,
        nextExpectedDateEpochMillis = nextExpectedDateEpochMillis,
        lastOccurredEpochMillis = lastOccurredEpochMillis,
        categoryId = categoryId,
        merchantId = merchantId,
        accountId = accountId,
        status =
            `in`.bankit.core.model.RecurringStatus
                .valueOf(status),
        confidenceScore = confidenceScore,
        notes = notes,
        intervalDays = intervalDays,
        occurrenceCount = occurrenceCount,
    )

fun `in`.bankit.core.model.RecurringSeries.toEntity(): RecurringSeriesEntity =
    RecurringSeriesEntity(
        id = id,
        name = name,
        cadence = cadence.name,
        expectedAmountMinor = expectedAmount.minorUnits,
        currency = expectedAmount.currency.value,
        toleranceDays = toleranceDays,
        toleranceMinor = toleranceMinor,
        nextExpectedDateEpochMillis = nextExpectedDateEpochMillis,
        lastOccurredEpochMillis = lastOccurredEpochMillis,
        categoryId = categoryId,
        merchantId = merchantId,
        accountId = accountId,
        status = status.name,
        confidenceScore = confidenceScore,
        notes = notes,
        intervalDays = intervalDays,
        occurrenceCount = occurrenceCount,
    )

fun SubscriptionEntity.toDomain(): `in`.bankit.core.model.Subscription =
    `in`.bankit.core.model.Subscription(
        id = id,
        name = name,
        merchantId = merchantId,
        accountId = accountId,
        categoryId = categoryId,
        billingCycle =
            `in`.bankit.core.model.SubscriptionBillingCycle
                .valueOf(billingCycle),
        amount = Money(amountMinor, CurrencyCode.of(currency)),
        nextRenewalDateEpochMillis = nextRenewalDateEpochMillis,
        status =
            `in`.bankit.core.model.SubscriptionStatus
                .valueOf(status),
        confidenceScore = confidenceScore,
        reminderDaysBefore = reminderDaysBefore,
        notes = notes,
    )

fun `in`.bankit.core.model.Subscription.toEntity(): SubscriptionEntity =
    SubscriptionEntity(
        id = id,
        name = name,
        merchantId = merchantId,
        accountId = accountId,
        categoryId = categoryId,
        billingCycle = billingCycle.name,
        amountMinor = amount.minorUnits,
        currency = amount.currency.value,
        nextRenewalDateEpochMillis = nextRenewalDateEpochMillis,
        status = status.name,
        confidenceScore = confidenceScore,
        reminderDaysBefore = reminderDaysBefore,
        notes = notes,
    )

fun InsightStateEntity.toDomain(): `in`.bankit.core.model.FinancialInsight {
    val basis: `in`.bankit.core.model.InsightBasis =
        if (basisJson.isNotBlank()) {
            runCatching { json.decodeFromString<`in`.bankit.core.model.InsightBasis>(basisJson) }
                .getOrDefault(
                    `in`.bankit.core.model
                        .InsightBasis(metricName = "N/A", formulaDescription = "N/A"),
                )
        } else {
            `in`.bankit.core.model
                .InsightBasis(metricName = "N/A", formulaDescription = "N/A")
        }

    return `in`.bankit.core.model.FinancialInsight(
        id = id,
        type =
            `in`.bankit.core.model.InsightType
                .valueOf(type),
        title = title,
        message = message,
        explanation = explanation,
        basis = basis,
        severity =
            `in`.bankit.core.model.InsightSeverity
                .valueOf(severity),
        confidenceScore = confidenceScore,
        isDismissed = isDismissed,
        isActioned = isActioned,
        createdAtEpochMillis = createdAtEpochMillis,
        targetEntityId = targetEntityId,
        actionLabel = actionLabel,
    )
}

fun `in`.bankit.core.model.FinancialInsight.toEntity(): InsightStateEntity =
    InsightStateEntity(
        id = id,
        type = type.name,
        title = title,
        message = message,
        explanation = explanation,
        basisJson = json.encodeToString(basis),
        severity = severity.name,
        confidenceScore = confidenceScore,
        isDismissed = isDismissed,
        isActioned = isActioned,
        createdAtEpochMillis = createdAtEpochMillis,
        targetEntityId = targetEntityId,
        actionLabel = actionLabel,
    )

fun ConsentArtifactEntity.toDomain(): ConsentArtifact =
    ConsentArtifact(
        id = id,
        consentHandle = consentHandle,
        providerId = providerId,
        fipId = fipId,
        institutionName = institutionName,
        accountNumberMasked = accountNumberMasked,
        status = ConsentStatus.valueOf(status),
        dataRangeStartEpochMillis = dataRangeStartEpochMillis,
        dataRangeEndEpochMillis = dataRangeEndEpochMillis,
        expireEpochMillis = expireEpochMillis,
        frequencyUnit = FrequencyUnit.valueOf(frequencyUnit),
        frequencyValue = frequencyValue,
        purposeText = purposeText,
        fetchType = FetchType.valueOf(fetchType),
        createdAtEpochMillis = createdAtEpochMillis,
        revokedAtEpochMillis = revokedAtEpochMillis,
        signature = signature,
    )

fun ConsentArtifact.toEntity(): ConsentArtifactEntity =
    ConsentArtifactEntity(
        id = id,
        consentHandle = consentHandle,
        providerId = providerId,
        fipId = fipId,
        institutionName = institutionName,
        accountNumberMasked = accountNumberMasked,
        status = status.name,
        dataRangeStartEpochMillis = dataRangeStartEpochMillis,
        dataRangeEndEpochMillis = dataRangeEndEpochMillis,
        expireEpochMillis = expireEpochMillis,
        frequencyUnit = frequencyUnit.name,
        frequencyValue = frequencyValue,
        purposeText = purposeText,
        fetchType = fetchType.name,
        createdAtEpochMillis = createdAtEpochMillis,
        revokedAtEpochMillis = revokedAtEpochMillis,
        signature = signature,
    )

fun SyncDeviceEntity.toDomain(): SyncDevice =
    SyncDevice(
        deviceId = deviceId,
        deviceName = deviceName,
        publicKeyHex = publicKeyHex,
        enrolledAtEpochMillis = enrolledAtEpochMillis,
        lastSeenEpochMillis = lastSeenEpochMillis,
        isRevoked = isRevoked,
        trustState = DeviceTrustState.valueOf(trustState),
    )

fun SyncDevice.toEntity(): SyncDeviceEntity =
    SyncDeviceEntity(
        deviceId = deviceId,
        deviceName = deviceName,
        publicKeyHex = publicKeyHex,
        enrolledAtEpochMillis = enrolledAtEpochMillis,
        lastSeenEpochMillis = lastSeenEpochMillis,
        isRevoked = isRevoked,
        trustState = trustState.name,
    )

fun SyncChangeEntity.toDomain(): SyncChange =
    SyncChange(
        id = id,
        changeSeq = changeSeq,
        entityType = entityType,
        entityId = entityId,
        operationType = SyncOperationType.valueOf(operationType),
        encryptedPayload = encryptedPayload,
        nonceHex = nonceHex,
        authTagHex = authTagHex,
        deviceId = deviceId,
        createdEpochMillis = createdEpochMillis,
        isAcknowledged = isAcknowledged,
    )

fun SyncChange.toEntity(): SyncChangeEntity =
    SyncChangeEntity(
        id = id,
        changeSeq = changeSeq,
        entityType = entityType,
        entityId = entityId,
        operationType = operationType.name,
        encryptedPayload = encryptedPayload,
        nonceHex = nonceHex,
        authTagHex = authTagHex,
        deviceId = deviceId,
        createdEpochMillis = createdEpochMillis,
        isAcknowledged = isAcknowledged,
    )

fun SyncTombstoneEntity.toDomain(): SyncTombstone =
    SyncTombstone(
        id = id,
        entityType = entityType,
        entityId = entityId,
        deletedAtEpochMillis = deletedAtEpochMillis,
        deviceId = deviceId,
        syncSeq = syncSeq,
    )

fun SyncTombstone.toEntity(): SyncTombstoneEntity =
    SyncTombstoneEntity(
        id = id,
        entityType = entityType,
        entityId = entityId,
        deletedAtEpochMillis = deletedAtEpochMillis,
        deviceId = deviceId,
        syncSeq = syncSeq,
    )

fun SyncConflictEntity.toDomain(): SyncConflict =
    SyncConflict(
        id = id,
        entityType = entityType,
        entityId = entityId,
        localChangeId = localChangeId,
        remoteChangeId = remoteChangeId,
        conflictType = ConflictType.valueOf(conflictType),
        localStateJson = localStateJson,
        remoteStateJson = remoteStateJson,
        status = ConflictStatus.valueOf(status),
        detectedAtEpochMillis = detectedAtEpochMillis,
        resolvedAtEpochMillis = resolvedAtEpochMillis,
        resolutionChoice = resolutionChoice?.let { ConflictResolutionChoice.valueOf(it) },
    )

fun SyncConflict.toEntity(): SyncConflictEntity =
    SyncConflictEntity(
        id = id,
        entityType = entityType,
        entityId = entityId,
        localChangeId = localChangeId,
        remoteChangeId = remoteChangeId,
        conflictType = conflictType.name,
        localStateJson = localStateJson,
        remoteStateJson = remoteStateJson,
        status = status.name,
        detectedAtEpochMillis = detectedAtEpochMillis,
        resolvedAtEpochMillis = resolvedAtEpochMillis,
        resolutionChoice = resolutionChoice?.name,
    )
