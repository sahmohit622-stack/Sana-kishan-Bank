package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CoopDao {
  @Query("SELECT * FROM users WHERE username = :username")
  suspend fun getUserByUsername(username: String): UserEntity?

  @Query("SELECT * FROM users WHERE memberId = :memberId LIMIT 1")
  suspend fun getUserByMemberId(memberId: Long): UserEntity?

  @Query("SELECT * FROM users")
  fun getAllUsers(): Flow<List<UserEntity>>

  @Query("SELECT * FROM users")
  suspend fun getAllUsersSync(): List<UserEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertUser(user: UserEntity): Long

  @Query("UPDATE users SET passwordHash = :newPassword WHERE memberId = :memberId")
  suspend fun updatePasswordForMember(memberId: Long, newPassword: String)

  @Query("DELETE FROM users WHERE username = :username")
  suspend fun deleteUserByUsername(username: String)

  // Members
  @Query("SELECT * FROM members")
  fun getAllMembers(): Flow<List<MemberEntity>>

  @Query("SELECT * FROM members WHERE id = :id")
  suspend fun getMemberById(id: Long): MemberEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMember(member: MemberEntity): Long

  @Update
  suspend fun updateMember(member: MemberEntity)

  @Query("DELETE FROM notifications WHERE memberId = :memberId")
  suspend fun deleteNotificationsByMemberId(memberId: Long)

  @Query("DELETE FROM password_requests WHERE memberId = :memberId")
  suspend fun deletePasswordRequestsByMemberId(memberId: Long)

  @Query("SELECT * FROM members")
  suspend fun getAllMembersSync(): List<MemberEntity>

  @Query("SELECT * FROM daybook_entries")
  suspend fun getAllDayBookEntriesSync(): List<DayBookEntity>

  @Query("SELECT * FROM loans")
  suspend fun getAllLoansSync(): List<LoanEntity>

  @Query("DELETE FROM members WHERE id = :id")
  suspend fun deleteMemberById(id: Long)

  @Query("DELETE FROM users WHERE memberId = :memberId")
  suspend fun deleteUserByMemberId(memberId: Long)

  @Query("DELETE FROM loans WHERE memberId = :memberId")
  suspend fun deleteLoansByMemberId(memberId: Long)

  @Query("DELETE FROM daybook_entries WHERE memberId = :memberId")
  suspend fun deleteDayBookByMemberId(memberId: Long)

  @Query("DELETE FROM daybook_entries WHERE id = :id")
  suspend fun deleteDayBookEntryById(id: Long)

  @Query("DELETE FROM loans WHERE id = :id")
  suspend fun deleteLoanById(id: Long)

  @Query("DELETE FROM notices WHERE id = :id")
  suspend fun deleteNoticeById(id: Long)

  @Query("DELETE FROM password_requests WHERE id = :id")
  suspend fun deletePasswordRequestById(id: Long)

  @Query("DELETE FROM members")
  suspend fun clearAllMembers()

  @Query("DELETE FROM users WHERE role = 'MEMBER'")
  suspend fun clearAllMemberUsers()

  @Query("DELETE FROM loans")
  suspend fun clearAllLoans()

  @Query("DELETE FROM daybook_entries")
  suspend fun clearAllDayBookEntries()

  @Query("DELETE FROM password_requests")
  suspend fun clearAllPasswordRequests()

  @Query("UPDATE members SET passbookPhotoUri = :photoUri WHERE id = :memberId")
  suspend fun updateMemberPassbookPhoto(memberId: Long, photoUri: String)

  @Query("UPDATE members SET totalSavings = totalSavings + :amount WHERE id = :memberId")
  suspend fun addSavingsToMember(memberId: Long, amount: Double)

  @Query("UPDATE members SET totalSavings = CASE WHEN totalSavings >= :amount THEN totalSavings - :amount ELSE 0.0 END WHERE id = :memberId")
  suspend fun deductSavingsFromMember(memberId: Long, amount: Double)

  // Day Book Record Queries
  @Query("SELECT * FROM daybook_entries WHERE id = :id")
  suspend fun getDayBookEntryById(id: Long): DayBookEntity?

  @Query("SELECT * FROM daybook_entries ORDER BY timestamp DESC")
  fun getAllDayBookEntries(): Flow<List<DayBookEntity>>

  @Query("SELECT * FROM daybook_entries WHERE memberId = :memberId ORDER BY timestamp DESC")
  fun getDayBookEntriesForMember(memberId: Long): Flow<List<DayBookEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertDayBookEntry(entry: DayBookEntity): Long

  @Update
  suspend fun updateDayBookEntry(entry: DayBookEntity)

  // Loan Management & Approval Queries
  @Query("SELECT * FROM loans ORDER BY id DESC")
  fun getAllLoans(): Flow<List<LoanEntity>>

  @Query("SELECT * FROM loans WHERE memberId = :memberId ORDER BY id DESC")
  fun getLoansForMember(memberId: Long): Flow<List<LoanEntity>>

  @Query("SELECT * FROM loans WHERE id = :id LIMIT 1")
  suspend fun getLoanById(id: Long): LoanEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertLoan(loan: LoanEntity): Long

  @Update
  suspend fun updateLoan(loan: LoanEntity)

  @Query("UPDATE loans SET status = :status, approvedAmount = :approvedAmount, adminNote = :note, remainingBalance = :approvedAmount, nextDueAmount = :nextDue WHERE id = :loanId")
  suspend fun updateLoanStatus(loanId: Long, status: String, approvedAmount: Double, note: String, nextDue: Double)

  // Notices
  @Query("SELECT * FROM notices ORDER BY timestamp DESC")
  fun getAllNotices(): Flow<List<NoticeEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertNotice(notice: NoticeEntity): Long

  // Cooperative Settings
  @Query("SELECT * FROM coop_settings WHERE id = 1")
  fun getCoopSettings(): Flow<CoopSettingEntity?>

  @Query("SELECT * FROM coop_settings WHERE id = 1")
  suspend fun getCoopSettingsSync(): CoopSettingEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertOrUpdateSettings(settings: CoopSettingEntity)

  // Password Reset Requests
  @Query("SELECT * FROM password_requests ORDER BY timestamp DESC")
  fun getAllPasswordRequests(): Flow<List<PasswordResetRequestEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPasswordRequest(req: PasswordResetRequestEntity): Long

  @Query("UPDATE password_requests SET status = 'Resolved' WHERE id = :id")
  suspend fun resolvePasswordRequest(id: Long)

  // Audit Logs
  @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC")
  fun getAllAuditLogs(): Flow<List<AuditLogEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAuditLog(log: AuditLogEntity)

  // Notifications (Strictly personal member notifications within retention window; exclude broadcast Notices and null memberId)
  @Query("SELECT * FROM notifications WHERE memberId = :memberId AND type != 'Notice' AND timestamp >= :minTimestamp ORDER BY timestamp DESC")
  fun getNotifications(memberId: Long, minTimestamp: Long): Flow<List<NotificationEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertNotification(notification: NotificationEntity): Long

  @Query("UPDATE notifications SET isRead = 1 WHERE memberId = :memberId AND isRead = 0")
  suspend fun markMemberNotificationsAsRead(memberId: Long)

  @Query("DELETE FROM notifications WHERE id = :id")
  suspend fun deleteNotificationById(id: Long)

  @Query("DELETE FROM notifications WHERE type = 'Notice' OR memberId IS NULL")
  suspend fun deleteBroadcastOrOrphanNotifications(): Int

  @Query("DELETE FROM notifications WHERE timestamp < :cutoffTimestamp")
  suspend fun deleteNotificationsBefore(cutoffTimestamp: Long): Int

  @Query("DELETE FROM notifications")
  suspend fun clearAllNotifications()
}
