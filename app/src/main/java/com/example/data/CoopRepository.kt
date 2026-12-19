package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

class CoopRepository(private val context: Context, private val dao: CoopDao) {

  init {
    FirebaseSyncManager.listenAndSyncFromFirestore(context, dao)
  }

  suspend fun getUserByUsername(username: String) = dao.getUserByUsername(username)
  suspend fun getUserByMemberId(memberId: Long) = dao.getUserByMemberId(memberId)
  suspend fun getAllUsersSync() = dao.getAllUsersSync()
  val allUsers = dao.getAllUsers()

  suspend fun insertUser(user: UserEntity): Long {
    val id = dao.insertUser(user)
    val saved = user.copy(id = if (user.id == 0L) id else user.id)
    FirebaseSyncManager.syncUser(saved)
    return id
  }

  suspend fun deleteUser(username: String) {
    dao.deleteUserByUsername(username)
    FirebaseSyncManager.deleteUser(username)
  }

  suspend fun updatePasswordForMember(memberId: Long, newPass: String) {
    dao.updatePasswordForMember(memberId, newPass)
    val user = dao.getUserByMemberId(memberId)
    if (user != null) {
      FirebaseSyncManager.syncUser(user)
    }
  }

  val allMembers = dao.getAllMembers()
  suspend fun getMemberById(id: Long) = dao.getMemberById(id)

  suspend fun insertMember(member: MemberEntity): Long {
    val id = dao.insertMember(member)
    val saved = member.copy(id = if (member.id == 0L) id else member.id)
    FirebaseSyncManager.syncMember(saved)
    return id
  }

  suspend fun updateMember(member: MemberEntity) {
    dao.updateMember(member)
    FirebaseSyncManager.syncMember(member)
  }

  suspend fun deleteMember(memberId: Long) {
    dao.deleteMemberById(memberId)
    dao.deleteUserByMemberId(memberId)
    dao.deleteLoansByMemberId(memberId)
    dao.deleteDayBookByMemberId(memberId)
    dao.deleteNotificationsByMemberId(memberId)
    dao.deletePasswordRequestsByMemberId(memberId)
    FirebaseSyncManager.deleteMember(memberId)
  }

  suspend fun cleanOrphanData() {
    val members = dao.getAllMembersSync()
    val validMemberIds = members.map { it.id }.toSet()

    val daybooks = dao.getAllDayBookEntriesSync()
    for (entry in daybooks) {
      if (entry.memberId != null && !validMemberIds.contains(entry.memberId)) {
        dao.deleteDayBookEntryById(entry.id)
      }
    }

    val loans = dao.getAllLoansSync()
    for (loan in loans) {
      if (!validMemberIds.contains(loan.memberId)) {
        dao.deleteLoanById(loan.id)
      }
    }

    dao.deleteBroadcastOrOrphanNotifications()
    dao.deleteNotificationsBefore(System.currentTimeMillis() - NOTIFICATION_RETENTION_MS)
  }

  suspend fun clearAllDemoData() {
    dao.clearAllMembers()
    dao.clearAllMemberUsers()
    dao.clearAllLoans()
    dao.clearAllDayBookEntries()
    dao.clearAllPasswordRequests()
    dao.clearAllNotifications()
    FirebaseSyncManager.clearAllFirestoreData()
  }

  suspend fun updateMemberPassbookPhoto(memberId: Long, uri: String) {
    dao.updateMemberPassbookPhoto(memberId, uri)
    val m = dao.getMemberById(memberId)
    if (m != null) {
      FirebaseSyncManager.syncMember(m)
    }
  }

  suspend fun addSavingsToMember(memberId: Long, amount: Double) {
    dao.addSavingsToMember(memberId, amount)
    val m = dao.getMemberById(memberId)
    if (m != null) {
      FirebaseSyncManager.syncMember(m)
    }
  }

  suspend fun deductSavingsFromMember(memberId: Long, amount: Double) {
    dao.deductSavingsFromMember(memberId, amount)
    val m = dao.getMemberById(memberId)
    if (m != null) {
      FirebaseSyncManager.syncMember(m)
    }
  }

  // Day Book Record
  val allDayBookEntries = dao.getAllDayBookEntries()
  fun getDayBookEntriesForMember(memberId: Long) = dao.getDayBookEntriesForMember(memberId)

  suspend fun insertDayBookEntry(entry: DayBookEntity): Long {
    val id = dao.insertDayBookEntry(entry)
    val saved = entry.copy(id = if (entry.id == 0L) id else entry.id)
    FirebaseSyncManager.syncDayBook(saved)
    return id
  }

  suspend fun updateDayBookEntry(entry: DayBookEntity) {
    dao.updateDayBookEntry(entry)
    FirebaseSyncManager.syncDayBook(entry)
  }

  suspend fun deleteDayBookEntry(id: Long) {
    val entry = dao.getDayBookEntryById(id)
    if (entry != null) {
      val mId = entry.memberId
      if (mId != null) {
        val member = dao.getMemberById(mId)
        if (member != null) {
          if (entry.entryType == "CASH_IN") {
            val newSavings = (member.totalSavings - entry.amount).coerceAtLeast(0.0)
            val updated = member.copy(totalSavings = newSavings)
            dao.updateMember(updated)
            FirebaseSyncManager.syncMember(updated)
          } else if (entry.entryType == "CASH_OUT") {
            if (entry.category.contains("Withdrawal", ignoreCase = true) ||
                entry.category.contains("बचत", ignoreCase = true) ||
                entry.particulars.contains("Savings", ignoreCase = true)) {
              val newSavings = member.totalSavings + entry.amount
              val updated = member.copy(totalSavings = newSavings)
              dao.updateMember(updated)
              FirebaseSyncManager.syncMember(updated)
            }
          }
        }
      }
      dao.deleteDayBookEntryById(id)
      FirebaseSyncManager.deleteDayBook(id)
    }
  }

  // Loans & Approvals
  val allLoans = dao.getAllLoans()
  fun getLoansForMember(memberId: Long) = dao.getLoansForMember(memberId)

  suspend fun addLoan(loan: LoanEntity): Long {
    val id = dao.insertLoan(loan)
    val saved = loan.copy(id = if (loan.id == 0L) id else loan.id)
    FirebaseSyncManager.syncLoan(saved)
    return id
  }

  suspend fun updateLoan(loan: LoanEntity) {
    dao.updateLoan(loan)
    FirebaseSyncManager.syncLoan(loan)
  }

  suspend fun deleteLoan(id: Long) {
    dao.deleteLoanById(id)
    FirebaseSyncManager.deleteLoan(id)
  }

  suspend fun updateLoanStatus(loanId: Long, status: String, approvedAmount: Double, note: String, nextDue: Double) {
    dao.updateLoanStatus(loanId, status, approvedAmount, note, nextDue)
    val loan = dao.getLoanById(loanId)
    if (loan != null) {
      FirebaseSyncManager.syncLoan(loan)
    }
  }

  // Notices
  val allNotices = dao.getAllNotices()

  suspend fun insertNotice(n: NoticeEntity): Long {
    val id = dao.insertNotice(n)
    val saved = n.copy(id = if (n.id == 0L) id else n.id)
    FirebaseSyncManager.syncNotice(saved)
    return id
  }

  suspend fun deleteNotice(id: Long) {
    dao.deleteNoticeById(id)
    FirebaseSyncManager.deleteNotice(id)
  }

  // Settings
  val coopSettings = dao.getCoopSettings()
  suspend fun getCoopSettingsSync() = dao.getCoopSettingsSync()

  suspend fun updateSettings(s: CoopSettingEntity) {
    dao.insertOrUpdateSettings(s)
    FirebaseSyncManager.syncSettings(s)
  }

  // Password requests
  val allPasswordRequests = dao.getAllPasswordRequests()

  suspend fun insertPasswordRequest(r: PasswordResetRequestEntity): Long {
    val id = dao.insertPasswordRequest(r)
    val saved = r.copy(id = if (r.id == 0L) id else r.id)
    FirebaseSyncManager.syncPasswordRequest(saved)
    return id
  }

  suspend fun resolvePasswordRequest(id: Long) {
    dao.resolvePasswordRequest(id)
  }

  suspend fun deletePasswordRequest(id: Long) {
    dao.deletePasswordRequestById(id)
    FirebaseSyncManager.deletePasswordRequest(id)
  }

  val allAuditLogs = dao.getAllAuditLogs()
  suspend fun insertAuditLog(log: AuditLogEntity) = dao.insertAuditLog(log)

  fun getNotifications(
    memberId: Long,
    minTimestamp: Long = System.currentTimeMillis() - NOTIFICATION_RETENTION_MS
  ) = dao.getNotifications(memberId, minTimestamp)

  suspend fun insertNotification(n: NotificationEntity, nowMs: Long = System.currentTimeMillis()): Long {
    val cutoff = nowMs - NOTIFICATION_RETENTION_MS
    dao.deleteBroadcastOrOrphanNotifications()
    dao.deleteNotificationsBefore(cutoff)
    val id = dao.insertNotification(n)
    val saved = n.copy(id = if (n.id == 0L) id else n.id)
    FirebaseSyncManager.syncNotification(saved)
    return id
  }

  suspend fun cleanupNotificationHistory(nowMs: Long = System.currentTimeMillis()): Int {
    val cutoff = nowMs - NOTIFICATION_RETENTION_MS
    val removedInvalid = dao.deleteBroadcastOrOrphanNotifications()
    val removedOld = dao.deleteNotificationsBefore(cutoff)
    FirebaseSyncManager.cleanupExpiredAndInvalidNotifications(cutoff)
    return removedInvalid + removedOld
  }

  suspend fun markMemberNotificationsAsRead(memberId: Long) {
    dao.markMemberNotificationsAsRead(memberId)
    FirebaseSyncManager.markNotificationsAsRead(memberId)
  }

  companion object {
    const val NOTIFICATION_RETENTION_DAYS = 30L
    const val NOTIFICATION_RETENTION_MS = NOTIFICATION_RETENTION_DAYS * 24L * 60L * 60L * 1000L
  }
}

