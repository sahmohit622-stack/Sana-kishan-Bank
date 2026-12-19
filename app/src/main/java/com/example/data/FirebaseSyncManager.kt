package com.example.data

import android.content.Context
import android.util.Log
import com.example.util.NotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object FirebaseSyncManager {
  private const val TAG = "FirebaseSyncManager"
  private const val DATABASE_ID = "ai-studio-android-sanakish-37586b57-afeb-445f-a4b6-560e69b403ae"

  @Volatile
  var currentLoggedInMemberId: Long? = null

  private val firestore: FirebaseFirestore by lazy {
    try {
      FirebaseFirestore.getInstance(DATABASE_ID)
    } catch (e: Exception) {
      Log.w(TAG, "Fallback to default firestore instance: ${e.message}")
      Firebase.firestore
    }
  }

  // -------------------------------------------------------------------
  // MEMBERS SYNC
  // -------------------------------------------------------------------
  fun syncMember(member: MemberEntity) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val data = mapOf(
          "id" to member.id,
          "membershipNumber" to member.membershipNumber,
          "sfaclDigitalId" to member.sfaclDigitalId,
          "fullName" to member.fullName,
          "nepaliName" to member.nepaliName,
          "gender" to member.gender,
          "dob" to member.dob,
          "citizenshipNo" to member.citizenshipNo,
          "mobile" to member.mobile,
          "email" to member.email,
          "address" to member.address,
          "guardianName" to member.guardianName,
          "groupNumber" to member.groupNumber,
          "accountNumber" to member.accountNumber,
          "accountOpenDate" to member.accountOpenDate,
          "province" to member.province,
          "district" to member.district,
          "municipality" to member.municipality,
          "ward" to member.ward,
          "tole" to member.tole,
          "occupation" to member.occupation,
          "nominee" to member.nominee,
          "photoUri" to (member.photoUri ?: ""),
          "citizenshipFrontUri" to (member.citizenshipFrontUri ?: ""),
          "citizenshipBackUri" to (member.citizenshipBackUri ?: ""),
          "passbookPhotoUri" to (member.passbookPhotoUri ?: ""),
          "shareBalance" to member.shareBalance,
          "totalSavings" to member.totalSavings,
          "totalLoan" to member.totalLoan,
          "status" to member.status,
          "kycStatus" to member.kycStatus,
          "updatedAt" to System.currentTimeMillis()
        )
        firestore.collection("members").document(member.id.toString()).set(data)
          .addOnSuccessListener { Log.d(TAG, "Member ${member.id} synced to Firebase") }
          .addOnFailureListener { e -> Log.e(TAG, "Failed syncing member ${member.id} to Firebase", e) }
      } catch (e: Exception) {
        Log.e(TAG, "Error in syncMember", e)
      }
    }
  }

  fun deleteMember(memberId: Long) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        firestore.collection("members").document(memberId.toString()).delete()
          .addOnSuccessListener { Log.d(TAG, "Member $memberId deleted from Firebase") }
          .addOnFailureListener { e -> Log.e(TAG, "Failed deleting member $memberId from Firebase", e) }

        firestore.collection("users").document("user_member_$memberId").delete()

        // Delete member daybook entries from Firestore
        firestore.collection("daybook_entries")
          .whereEqualTo("memberId", memberId)
          .get()
          .addOnSuccessListener { snapshot ->
            for (doc in snapshot.documents) {
              doc.reference.delete()
            }
          }

        // Delete member loans from Firestore
        firestore.collection("loans")
          .whereEqualTo("memberId", memberId)
          .get()
          .addOnSuccessListener { snapshot ->
            for (doc in snapshot.documents) {
              doc.reference.delete()
            }
          }

        // Delete member notifications from Firestore
        firestore.collection("notifications")
          .whereEqualTo("memberId", memberId)
          .get()
          .addOnSuccessListener { snapshot ->
            for (doc in snapshot.documents) {
              doc.reference.delete()
            }
          }

        // Delete member password requests from Firestore
        firestore.collection("password_requests")
          .whereEqualTo("memberId", memberId)
          .get()
          .addOnSuccessListener { snapshot ->
            for (doc in snapshot.documents) {
              doc.reference.delete()
            }
          }
      } catch (e: Exception) {
        Log.e(TAG, "Error in deleteMember from Firebase", e)
      }
    }
  }

  // -------------------------------------------------------------------
  // DAY BOOK SYNC
  // -------------------------------------------------------------------
  fun syncDayBook(entry: DayBookEntity) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val data = mapOf(
          "id" to entry.id,
          "entryNo" to entry.entryNo,
          "voucherNo" to entry.voucherNo,
          "date" to entry.date,
          "entryType" to entry.entryType,
          "category" to entry.category,
          "memberId" to (entry.memberId ?: -1L),
          "memberName" to entry.memberName,
          "particulars" to entry.particulars,
          "amount" to entry.amount,
          "physicalSlipImageUri" to (entry.physicalSlipImageUri ?: ""),
          "recordedBy" to entry.recordedBy,
          "timestamp" to entry.timestamp
        )
        firestore.collection("daybook_entries").document(entry.id.toString()).set(data)
          .addOnSuccessListener { Log.d(TAG, "Daybook entry ${entry.id} synced to Firebase") }
          .addOnFailureListener { e -> Log.e(TAG, "Failed syncing daybook entry ${entry.id}", e) }
      } catch (e: Exception) {
        Log.e(TAG, "Error in syncDayBook", e)
      }
    }
  }

  fun deleteDayBook(id: Long) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        firestore.collection("daybook_entries").document(id.toString()).delete()
          .addOnSuccessListener { Log.d(TAG, "Daybook entry $id deleted from Firebase") }
      } catch (e: Exception) {
        Log.e(TAG, "Error in deleteDayBook", e)
      }
    }
  }

  // -------------------------------------------------------------------
  // LOANS SYNC
  // -------------------------------------------------------------------
  fun syncLoan(loan: LoanEntity) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val data = mapOf(
          "id" to loan.id,
          "loanNumber" to loan.loanNumber,
          "memberId" to loan.memberId,
          "memberName" to loan.memberName,
          "memberMobile" to loan.memberMobile,
          "loanType" to loan.loanType,
          "requestedAmount" to loan.requestedAmount,
          "approvedAmount" to loan.approvedAmount,
          "interestRate" to loan.interestRate,
          "tenureMonths" to loan.tenureMonths,
          "repaymentFrequency" to loan.repaymentFrequency,
          "purpose" to loan.purpose,
          "collateral" to loan.collateral,
          "guarantor" to loan.guarantor,
          "status" to loan.status,
          "adminNote" to loan.adminNote,
          "appliedDate" to loan.appliedDate,
          "remainingBalance" to loan.remainingBalance,
          "nextDueDate" to loan.nextDueDate,
          "nextDueAmount" to loan.nextDueAmount
        )
        firestore.collection("loans").document(loan.id.toString()).set(data)
          .addOnSuccessListener { Log.d(TAG, "Loan ${loan.id} synced to Firebase") }
      } catch (e: Exception) {
        Log.e(TAG, "Error in syncLoan", e)
      }
    }
  }

  fun deleteLoan(id: Long) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        firestore.collection("loans").document(id.toString()).delete()
      } catch (e: Exception) {
        Log.e(TAG, "Error in deleteLoan", e)
      }
    }
  }

  // -------------------------------------------------------------------
  // NOTICES SYNC
  // -------------------------------------------------------------------
  fun syncNotice(n: NoticeEntity) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val data = mapOf(
          "id" to n.id,
          "title" to n.title,
          "content" to n.content,
          "publishedDate" to n.publishedDate,
          "priority" to n.priority,
          "publishedBy" to n.publishedBy,
          "timestamp" to n.timestamp
        )
        firestore.collection("notices").document(n.id.toString()).set(data)
      } catch (e: Exception) {
        Log.e(TAG, "Error in syncNotice", e)
      }
    }
  }

  fun deleteNotice(id: Long) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        firestore.collection("notices").document(id.toString()).delete()
          .addOnSuccessListener { Log.d(TAG, "Notice $id deleted from Firebase") }
      } catch (e: Exception) {
        Log.e(TAG, "Error in deleteNotice", e)
      }
    }
  }

  // -------------------------------------------------------------------
  // NOTIFICATIONS SYNC
  // -------------------------------------------------------------------
  fun syncNotification(notif: NotificationEntity) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val docId = if (notif.id > 0) notif.id.toString() else "notif_${System.currentTimeMillis()}"
        val data = mapOf(
          "id" to notif.id,
          "memberId" to (notif.memberId ?: -1L),
          "title" to notif.title,
          "message" to notif.message,
          "type" to notif.type,
          "timestamp" to notif.timestamp,
          "isRead" to notif.isRead
        )
        firestore.collection("notifications").document(docId).set(data)
          .addOnSuccessListener { Log.d(TAG, "Notification synced to Firebase for member ${notif.memberId}") }
      } catch (e: Exception) {
        Log.e(TAG, "Error in syncNotification", e)
      }
    }
  }

  fun markNotificationsAsRead(memberId: Long) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        firestore.collection("notifications")
          .whereEqualTo("memberId", memberId)
          .whereEqualTo("isRead", false)
          .get()
          .addOnSuccessListener { snapshot ->
            for (doc in snapshot.documents) {
              doc.reference.update("isRead", true)
            }
          }
      } catch (e: Exception) {
        Log.e(TAG, "Error in markNotificationsAsRead", e)
      }
    }
  }

  fun cleanupExpiredAndInvalidNotifications(cutoffTimestamp: Long) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        firestore.collection("notifications")
          .whereLessThan("timestamp", cutoffTimestamp)
          .get()
          .addOnSuccessListener { snapshot ->
            for (doc in snapshot.documents) {
              doc.reference.delete()
            }
          }

        firestore.collection("notifications")
          .whereEqualTo("memberId", -1L)
          .get()
          .addOnSuccessListener { snapshot ->
            for (doc in snapshot.documents) {
              doc.reference.delete()
            }
          }

        firestore.collection("notifications")
          .whereEqualTo("type", "Notice")
          .get()
          .addOnSuccessListener { snapshot ->
            for (doc in snapshot.documents) {
              doc.reference.delete()
            }
          }
      } catch (e: Exception) {
        Log.e(TAG, "Error in cleanupExpiredAndInvalidNotifications", e)
      }
    }
  }

  // -------------------------------------------------------------------
  // USERS & SETTINGS SYNC
  // -------------------------------------------------------------------
  fun syncUser(user: UserEntity) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val docId = if (user.memberId != null) "user_member_${user.memberId}" else "user_${user.username}"
        val data = mapOf(
          "id" to user.id,
          "username" to user.username,
          "passwordHash" to user.passwordHash,
          "role" to user.role,
          "memberId" to (user.memberId ?: -1L),
          "fullName" to user.fullName,
          "branchId" to user.branchId,
          "status" to user.status
        )
        firestore.collection("users").document(docId).set(data)
      } catch (e: Exception) {
        Log.e(TAG, "Error in syncUser", e)
      }
    }
  }

  fun deleteUser(username: String) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        firestore.collection("users").document("user_$username").delete()
      } catch (e: Exception) {
        Log.e(TAG, "Error in deleteUser", e)
      }
    }
  }

  fun syncSettings(s: CoopSettingEntity) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val data = mapOf(
          "id" to s.id,
          "presidentName" to s.presidentName,
          "treasurerName" to s.treasurerName,
          "managerName" to s.managerName,
          "coopName" to s.coopName,
          "coopAddress" to s.coopAddress,
          "contactNumber" to s.contactNumber,
          "registrationNumber" to s.registrationNumber
        )
        firestore.collection("coop_settings").document("settings_1").set(data)
      } catch (e: Exception) {
        Log.e(TAG, "Error in syncSettings", e)
      }
    }
  }

  fun syncPasswordRequest(r: PasswordResetRequestEntity) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val data = mapOf(
          "id" to r.id,
          "memberId" to r.memberId,
          "memberName" to r.memberName,
          "mobile" to r.mobile,
          "reason" to r.reason,
          "status" to r.status,
          "requestedAt" to r.requestedAt,
          "timestamp" to r.timestamp
        )
        firestore.collection("password_requests").document(r.id.toString()).set(data)
      } catch (e: Exception) {
        Log.e(TAG, "Error in syncPasswordRequest", e)
      }
    }
  }

  fun deletePasswordRequest(id: Long) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        firestore.collection("password_requests").document(id.toString()).delete()
      } catch (e: Exception) {
        Log.e(TAG, "Error in deletePasswordRequest", e)
      }
    }
  }

  fun clearAllFirestoreData() {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val collections = listOf("members", "daybook_entries", "loans", "notices", "password_requests", "users", "notifications")
        for (col in collections) {
          firestore.collection(col).get().addOnSuccessListener { snapshot ->
            for (doc in snapshot.documents) {
              doc.reference.delete()
            }
          }
        }
        firestore.collection("coop_settings").document("settings_1").delete()
      } catch (e: Exception) {
        Log.e(TAG, "Error in clearAllFirestoreData", e)
      }
    }
  }

  // -------------------------------------------------------------------
  // REAL-TIME SYNC FROM FIRESTORE -> ROOM
  // -------------------------------------------------------------------
  fun listenAndSyncFromFirestore(context: Context, dao: CoopDao) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        // Members listener with ADDED, MODIFIED, and REMOVED handling
        firestore.collection("members").addSnapshotListener { snapshot, e ->
          if (e != null || snapshot == null) return@addSnapshotListener
          CoroutineScope(Dispatchers.IO).launch {
            for (dc in snapshot.documentChanges) {
              val doc = dc.document
              val id = doc.getLong("id") ?: doc.id.toLongOrNull() ?: continue
              if (dc.type == DocumentChange.Type.REMOVED) {
                dao.deleteMemberById(id)
                dao.deleteUserByMemberId(id)
                dao.deleteLoansByMemberId(id)
                dao.deleteDayBookByMemberId(id)
                dao.deleteNotificationsByMemberId(id)
                dao.deletePasswordRequestsByMemberId(id)
              } else {
                try {
                  val m = MemberEntity(
                    id = id,
                    membershipNumber = doc.getString("membershipNumber") ?: "SKS-2083-000",
                    sfaclDigitalId = doc.getString("sfaclDigitalId") ?: "",
                    fullName = doc.getString("fullName") ?: "",
                    nepaliName = doc.getString("nepaliName") ?: "",
                    gender = doc.getString("gender") ?: "Male",
                    dob = doc.getString("dob") ?: "1992-04-10",
                    citizenshipNo = doc.getString("citizenshipNo") ?: "",
                    mobile = doc.getString("mobile") ?: "",
                    email = doc.getString("email") ?: "",
                    address = doc.getString("address") ?: "",
                    guardianName = doc.getString("guardianName") ?: "",
                    groupNumber = doc.getString("groupNumber") ?: "",
                    accountNumber = doc.getString("accountNumber") ?: "",
                    accountOpenDate = doc.getString("accountOpenDate") ?: "",
                    province = doc.getString("province") ?: "Madhesh Province",
                    district = doc.getString("district") ?: "Bara",
                    municipality = doc.getString("municipality") ?: "Pheta Rural Municipality",
                    ward = doc.getString("ward") ?: "01",
                    tole = doc.getString("tole") ?: "Triveni Tole",
                    occupation = doc.getString("occupation") ?: "",
                    nominee = doc.getString("nominee") ?: "",
                    photoUri = doc.getString("photoUri")?.ifBlank { null },
                    citizenshipFrontUri = doc.getString("citizenshipFrontUri")?.ifBlank { null },
                    citizenshipBackUri = doc.getString("citizenshipBackUri")?.ifBlank { null },
                    passbookPhotoUri = doc.getString("passbookPhotoUri")?.ifBlank { null },
                    shareBalance = doc.getDouble("shareBalance") ?: 0.0,
                    totalSavings = doc.getDouble("totalSavings") ?: 0.0,
                    totalLoan = doc.getDouble("totalLoan") ?: 0.0,
                    status = doc.getString("status") ?: "Active",
                    kycStatus = doc.getString("kycStatus") ?: "Verified"
                  )
                  dao.insertMember(m)
                } catch (ex: Exception) {
                  Log.w(TAG, "Error parsing member doc: ${ex.message}")
                }
              }
            }
          }
        }

        // Notices listener with permanent REMOVED handling and push notification on ADDED
        var isFirstNoticeSnapshot = true
        firestore.collection("notices").addSnapshotListener { snapshot, e ->
          if (e != null || snapshot == null) return@addSnapshotListener
          CoroutineScope(Dispatchers.IO).launch {
            val changes = snapshot.documentChanges
            for (dc in changes) {
              val doc = dc.document
              val id = doc.getLong("id") ?: doc.id.toLongOrNull() ?: 0L

              if (dc.type == DocumentChange.Type.REMOVED) {
                // Permanently delete from local Room database when removed in Firestore
                dao.deleteNoticeById(id)
                Log.d(TAG, "Notice $id deleted from Room due to Firestore REMOVED event")
              } else {
                if (dc.type == DocumentChange.Type.ADDED && !isFirstNoticeSnapshot) {
                  val title = doc.getString("title") ?: "New Notice Published"
                  val content = doc.getString("content") ?: ""
                  try {
                    NotificationHelper.showNoticeNotification(context, title, content)
                  } catch (ex: Exception) {
                    Log.w(TAG, "Error showing notice notification: ${ex.message}")
                  }
                }
                try {
                  val n = NoticeEntity(
                    id = id,
                    title = doc.getString("title") ?: "",
                    content = doc.getString("content") ?: "",
                    publishedDate = doc.getString("publishedDate") ?: "",
                    priority = doc.getString("priority") ?: "Normal",
                    publishedBy = doc.getString("publishedBy") ?: "Admin",
                    timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                  )
                  dao.insertNotice(n)
                } catch (ex: Exception) {
                  Log.w(TAG, "Error parsing notice doc: ${ex.message}")
                }
              }
            }
            isFirstNoticeSnapshot = false
          }
        }

        // Notifications listener with targeted member push notification, REMOVED handling, and 1-month auto-cleanup
        var isFirstNotifSnapshot = true
        firestore.collection("notifications").addSnapshotListener { snapshot, e ->
          if (e != null || snapshot == null) return@addSnapshotListener
          CoroutineScope(Dispatchers.IO).launch {
            val cutoff = System.currentTimeMillis() - CoopRepository.NOTIFICATION_RETENTION_MS
            dao.deleteBroadcastOrOrphanNotifications()
            dao.deleteNotificationsBefore(cutoff)

            for (dc in snapshot.documentChanges) {
              val doc = dc.document
              val id = doc.getLong("id")?.takeIf { it > 0 }
                ?: kotlin.math.abs(doc.id.hashCode().toLong()).coerceAtLeast(1L)

              if (dc.type == DocumentChange.Type.REMOVED) {
                dao.deleteNotificationById(id)
              } else {
                val rawMemberId = doc.getLong("memberId")
                val memberId = if (rawMemberId != null && rawMemberId > 0L) rawMemberId else null
                val title = doc.getString("title") ?: "Notification"
                val message = doc.getString("message") ?: ""
                val type = doc.getString("type") ?: "Transaction"
                val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                val isRead = doc.getBoolean("isRead") ?: false

                // Reject and delete broadcast Notice entries, orphan entries, or expired (>1 month) notifications
                if (memberId == null || type.equals("Notice", ignoreCase = true) || timestamp < cutoff) {
                  dao.deleteNotificationById(id)
                  try {
                    doc.reference.delete()
                  } catch (_: Exception) {}
                  continue
                }

                val entity = NotificationEntity(
                  id = id,
                  memberId = memberId,
                  title = title,
                  message = message,
                  type = type,
                  timestamp = timestamp,
                  isRead = isRead
                )
                dao.insertNotification(entity)

                // Push notification: strictly deliver to MEMBER's registered device (NOT admin/staff)
                if (dc.type == DocumentChange.Type.ADDED && !isFirstNotifSnapshot) {
                  val loggedInId = currentLoggedInMemberId
                  if (loggedInId != null && memberId == loggedInId && !isRead) {
                    try {
                      NotificationHelper.showTransactionNotification(context, title, message)
                    } catch (ex: Exception) {
                      Log.w(TAG, "Error showing member transaction notification: ${ex.message}")
                    }
                  }
                }
              }
            }
            isFirstNotifSnapshot = false
          }
        }

        // Users listener
        firestore.collection("users").addSnapshotListener { snapshot, e ->
          if (e != null || snapshot == null) return@addSnapshotListener
          CoroutineScope(Dispatchers.IO).launch {
            for (doc in snapshot.documents) {
              try {
                val u = UserEntity(
                  id = doc.getLong("id") ?: 0L,
                  username = doc.getString("username") ?: "",
                  passwordHash = doc.getString("passwordHash") ?: "",
                  role = doc.getString("role") ?: "MEMBER",
                  memberId = if (doc.contains("memberId") && doc.getLong("memberId") != -1L) doc.getLong("memberId") else null,
                  fullName = doc.getString("fullName") ?: "",
                  branchId = doc.getString("branchId") ?: "Pheta-01",
                  status = doc.getString("status") ?: "Active"
                )
                dao.insertUser(u)
              } catch (ex: Exception) {}
            }
          }
        }

        // Daybook listener
        firestore.collection("daybook_entries").addSnapshotListener { snapshot, e ->
          if (e != null || snapshot == null) return@addSnapshotListener
          CoroutineScope(Dispatchers.IO).launch {
            for (dc in snapshot.documentChanges) {
              val doc = dc.document
              val id = doc.getLong("id") ?: doc.id.toLongOrNull() ?: continue
              if (dc.type == DocumentChange.Type.REMOVED) {
                dao.deleteDayBookEntryById(id)
              } else {
                try {
                  val entry = DayBookEntity(
                    id = id,
                    entryNo = doc.getString("entryNo") ?: "",
                    voucherNo = doc.getString("voucherNo") ?: "",
                    date = doc.getString("date") ?: "",
                    entryType = doc.getString("entryType") ?: "CASH_IN",
                    category = doc.getString("category") ?: "",
                    memberId = if (doc.contains("memberId") && doc.getLong("memberId") != -1L) doc.getLong("memberId") else null,
                    memberName = doc.getString("memberName") ?: "",
                    particulars = doc.getString("particulars") ?: "",
                    amount = doc.getDouble("amount") ?: 0.0,
                    physicalSlipImageUri = doc.getString("physicalSlipImageUri"),
                    recordedBy = doc.getString("recordedBy") ?: "Staff",
                    timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                  )
                  dao.insertDayBookEntry(entry)
                } catch (ex: Exception) {}
              }
            }
          }
        }

        // Loans listener
        firestore.collection("loans").addSnapshotListener { snapshot, e ->
          if (e != null || snapshot == null) return@addSnapshotListener
          CoroutineScope(Dispatchers.IO).launch {
            for (dc in snapshot.documentChanges) {
              val doc = dc.document
              val id = doc.getLong("id") ?: doc.id.toLongOrNull() ?: continue
              if (dc.type == DocumentChange.Type.REMOVED) {
                dao.deleteLoanById(id)
              } else {
                try {
                  val loan = LoanEntity(
                    id = id,
                    loanNumber = doc.getString("loanNumber") ?: "",
                    memberId = doc.getLong("memberId") ?: 0L,
                    memberName = doc.getString("memberName") ?: "",
                    memberMobile = doc.getString("memberMobile") ?: "",
                    loanType = doc.getString("loanType") ?: "Agricultural",
                    requestedAmount = doc.getDouble("requestedAmount") ?: 0.0,
                    approvedAmount = doc.getDouble("approvedAmount") ?: 0.0,
                    interestRate = doc.getDouble("interestRate") ?: 12.0,
                    tenureMonths = doc.getLong("tenureMonths")?.toInt() ?: 12,
                    repaymentFrequency = doc.getString("repaymentFrequency") ?: "Monthly",
                    purpose = doc.getString("purpose") ?: "",
                    collateral = doc.getString("collateral") ?: "",
                    guarantor = doc.getString("guarantor") ?: "",
                    status = doc.getString("status") ?: "Pending",
                    adminNote = doc.getString("adminNote") ?: "",
                    appliedDate = doc.getString("appliedDate") ?: "",
                    remainingBalance = doc.getDouble("remainingBalance") ?: 0.0,
                    nextDueDate = doc.getString("nextDueDate") ?: "",
                    nextDueAmount = doc.getDouble("nextDueAmount") ?: 0.0
                  )
                  dao.insertLoan(loan)
                } catch (ex: Exception) {}
              }
            }
          }
        }

        // Settings listener
        firestore.collection("coop_settings").document("settings_1").addSnapshotListener { doc, e ->
          if (e != null || doc == null || !doc.exists()) return@addSnapshotListener
          CoroutineScope(Dispatchers.IO).launch {
            try {
              val s = CoopSettingEntity(
                id = 1,
                presidentName = doc.getString("presidentName") ?: "Dhupendra Sah",
                treasurerName = doc.getString("treasurerName") ?: "",
                managerName = doc.getString("managerName") ?: "",
                coopName = doc.getString("coopName") ?: "Sana Kishan Krishi Sahakari Sanstha Ltd",
                coopAddress = doc.getString("coopAddress") ?: "Pheta-01, Triveni, Bara",
                contactNumber = doc.getString("contactNumber") ?: "9845311121 / 9804200591",
                registrationNumber = doc.getString("registrationNumber") ?: "142/065/066"
              )
              dao.insertOrUpdateSettings(s)
            } catch (ex: Exception) {}
          }
        }
      } catch (ex: Exception) {
        Log.e(TAG, "Error setting up snapshot listeners", ex)
      }
    }
  }
}
