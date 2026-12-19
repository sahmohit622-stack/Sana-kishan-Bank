package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val username: String,
  val passwordHash: String,
  val role: String, // SUPER_ADMIN, ADMIN, MANAGER, STAFF, MEMBER
  val memberId: Long?,
  val fullName: String,
  val branchId: String = "Pheta-01",
  val status: String = "Active"
)

@Entity(tableName = "members")
data class MemberEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val membershipNumber: String,
  val sfaclDigitalId: String = "", // SFACL Digital Id ->
  val fullName: String, // Name ->
  val nepaliName: String = "",
  val gender: String = "Male",
  val dob: String = "1992-04-10",
  val citizenshipNo: String, // Citizenship NO ->
  val mobile: String, // Contact No ->
  val email: String = "",
  val address: String, // Address ->
  val guardianName: String = "", // Guardian Name ->
  val groupNumber: String = "समूह नं. ०५", // समूह नं ->
  val accountNumber: String = "", // खाता नं ->
  val accountOpenDate: String = "२०८०/०४/१५", // खाता सञ्चालन मिति ->
  val province: String = "Madhesh Province",
  val district: String = "Bara",
  val municipality: String = "Pheta Rural Municipality",
  val ward: String = "01",
  val tole: String = "Triveni Tole",
  val occupation: String = "Farmer",
  val nominee: String = "Family Nominee",
  val photoUri: String? = null, // Picture
  val citizenshipFrontUri: String? = null, // Front of citizenship
  val citizenshipBackUri: String? = null, // Back of citizenship
  val passbookPhotoUri: String? = null,
  val shareBalance: Double = 10000.0, // शेयर
  val totalSavings: Double = 0.0, // बचत
  val totalLoan: Double = 0.0, // ऋण
  val status: String = "Active",
  val kycStatus: String = "Verified"
) {
  val activeLoan: Double get() = totalLoan
}

@Entity(tableName = "daybook_entries")
data class DayBookEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val entryNo: String,
  val voucherNo: String,
  val date: String,
  val entryType: String, // "CASH_IN" or "CASH_OUT"
  val category: String, // "Savings Deposit", "Loan Installment", "Loan Disbursement", "Share Capital", "Office Expense", "Savings Withdrawal"
  val memberId: Long?,
  val memberName: String,
  val particulars: String,
  val amount: Double,
  val physicalSlipImageUri: String? = null,
  val recordedBy: String = "Staff",
  val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "loans")
data class LoanEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val loanNumber: String,
  val memberId: Long,
  val memberName: String = "",
  val memberMobile: String = "",
  val loanType: String, // Agricultural, Livestock, Business, Emergency, Personal, Education
  val requestedAmount: Double,
  val approvedAmount: Double,
  val interestRate: Double = 12.0,
  val tenureMonths: Int = 12,
  val repaymentFrequency: String = "Monthly",
  val purpose: String,
  val collateral: String = "Land Deed / Agricultural Land",
  val guarantor: String = "Certified Local Guarantor",
  val status: String = "Pending", // Pending, Approved, Rejected, Active, Closed
  val adminNote: String = "",
  val appliedDate: String = "Kartik 25, 2083",
  val remainingBalance: Double,
  val nextDueDate: String = "",
  val nextDueAmount: Double = 0.0
)

@Entity(tableName = "notices")
data class NoticeEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val content: String,
  val publishedDate: String,
  val priority: String = "Normal", // Normal, Urgent
  val publishedBy: String = "Coop Committee",
  val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "coop_settings")
data class CoopSettingEntity(
  @PrimaryKey val id: Int = 1,
  val presidentName: String = "Dhupendra Sah", // अध्यक्ष
  val treasurerName: String = "", // कोषाध्यक्ष
  val managerName: String = "",
  val coopName: String = "Sana Kishan Krishi Sahakari Sanstha Ltd",
  val coopAddress: String = "Pheta-01, Triveni, Bara",
  val contactNumber: String = "9845311121 / 9804200591",
  val registrationNumber: String = "142/065/066"
)

@Entity(tableName = "password_requests")
data class PasswordResetRequestEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val memberId: Long,
  val memberName: String,
  val mobile: String,
  val reason: String = "Forgot PIN/Password",
  val status: String = "Pending", // Pending, Resolved
  val requestedAt: String = "Kartik 25, 2083",
  val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val username: String,
  val role: String,
  val action: String,
  val timestamp: Long = System.currentTimeMillis(),
  val affectedRecord: String,
  val details: String
)

@Entity(tableName = "notifications")
data class NotificationEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val memberId: Long?,
  val title: String,
  val message: String,
  val type: String, // Info, Success, Alert, Loan, Notice
  val timestamp: Long = System.currentTimeMillis(),
  val isRead: Boolean = false
)
