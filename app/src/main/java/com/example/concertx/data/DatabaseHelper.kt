package com.example.concertx.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import com.example.concertx.R
import com.example.concertx.data.booking.BookingRequest
import com.example.concertx.data.booking.PaymentMethod
import com.example.concertx.data.booking.SeatSection
import com.example.concertx.data.booking.TicketStatus
import org.json.JSONArray
import org.json.JSONException
import java.io.IOException

class DatabaseHelper private constructor(private val appContext: Context) :
    SQLiteOpenHelper(appContext, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE Users (" +
                "UserID INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "Email TEXT, " +
                "Username TEXT UNIQUE, " +
                "PhoneNumber TEXT, " +
                "Password TEXT)"
        )
        db.execSQL(
            "CREATE TABLE Concerts (" +
                "ConcertID INTEGER PRIMARY KEY, " +
                "Title TEXT, " +
                "Artist TEXT, " +
                "Venue TEXT, " +
                "City TEXT, " +
                "Latitude REAL, " +
                "Longitude REAL, " +
                "Date TEXT, " +
                "Price INTEGER, " +
                "Image TEXT, " +
                "Description TEXT, " +
                "Stock INTEGER)"
        )
        db.execSQL(
            "CREATE TABLE \"Transaction\" (" +
                "TransactionID INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "UserId INTEGER, " +
                "ConcertId INTEGER, " +
                "Quantity INTEGER, " +
                "Section TEXT, " +
                "Seats TEXT, " +
                "PaymentMethod TEXT, " +
                "Status TEXT, " +
                "TicketCode TEXT UNIQUE, " +
                "TotalPrice INTEGER, " +
                "CreatedAt INTEGER, " +
                "PaymentDeadline INTEGER, " +
                "PaidAt INTEGER, " +
                "CheckedInAt INTEGER, " +
                "FOREIGN KEY(UserId) REFERENCES Users(UserID), " +
                "FOREIGN KEY(ConcertId) REFERENCES Concerts(ConcertID))"
        )
        db.execSQL(
            "CREATE TABLE BookedSeat (" +
                "ConcertId INTEGER, " +
                "Section TEXT, " +
                "Seat TEXT, " +
                "TransactionId INTEGER, " +
                "PRIMARY KEY(ConcertId, Section, Seat), " +
                "FOREIGN KEY(TransactionId) REFERENCES \"Transaction\"(TransactionID) ON DELETE CASCADE)"
        )
        seedDemoUser(db)
        seedBluffConcerts(db)
    }

    private fun seedBluffConcerts(db: SQLiteDatabase) {
        val concerts = try {
            val json = appContext.assets.open(BLUFF_CONCERTS_ASSET).bufferedReader().use { it.readText() }
            Concert.listFromJson(JSONArray(json))
        } catch (_: IOException) {
            emptyList()
        } catch (_: JSONException) {
            emptyList()
        }
        insertConcertRows(db, concerts)
    }

    private fun seedDemoUser(db: SQLiteDatabase) {
        val values = ContentValues().apply {
            put("Username", appContext.getString(R.string.demo_username))
            put("Password", appContext.getString(R.string.demo_password))
            put("Email", appContext.getString(R.string.demo_email))
            put("PhoneNumber", appContext.getString(R.string.demo_phone))
        }
        db.insert(TABLE_USERS, null, values)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS BookedSeat")
        db.execSQL("DROP TABLE IF EXISTS \"Transaction\"")
        db.execSQL("DROP TABLE IF EXISTS Concerts")
        db.execSQL("DROP TABLE IF EXISTS Users")
        onCreate(db)
    }

    fun insertUser(username: String, password: String, email: String, phoneNumber: String): Long {
        val values = ContentValues().apply {
            put("Username", username)
            put("Password", password)
            put("Email", email)
            put("PhoneNumber", phoneNumber)
        }
        return writableDatabase.insert(TABLE_USERS, null, values)
    }

    fun isUsernameTaken(username: String): Boolean =
        readableDatabase.rawQuery(
            "SELECT 1 FROM Users WHERE Username = ? LIMIT 1",
            arrayOf(username)
        ).use { it.moveToFirst() }

    fun findUserByCredentials(username: String, password: String): User? =
        readableDatabase.rawQuery(
            "SELECT UserID, Username, Email, PhoneNumber FROM Users WHERE Username = ? AND Password = ? LIMIT 1",
            arrayOf(username, password)
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toUser() else null }

    fun getUser(userId: Long): User? =
        readableDatabase.rawQuery(
            "SELECT UserID, Username, Email, PhoneNumber FROM Users WHERE UserID = ?",
            arrayOf(userId.toString())
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toUser() else null }

    fun insertConcerts(concerts: List<Concert>) {
        writableDatabase.transaction { insertConcertRows(this, concerts) }
    }

    private fun insertConcertRows(db: SQLiteDatabase, concerts: List<Concert>) {
        concerts.forEach { concert ->
            val values = ContentValues().apply {
                put("ConcertID", concert.id)
                put("Title", concert.title)
                put("Artist", concert.artist)
                put("Venue", concert.venue)
                put("City", concert.city)
                put("Latitude", concert.latitude)
                put("Longitude", concert.longitude)
                put("Date", concert.date)
                put("Price", concert.price)
                put("Image", concert.image)
                put("Description", concert.description)
                put("Stock", concert.stock)
            }
            db.insertWithOnConflict(TABLE_CONCERTS, null, values, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    fun getAllConcerts(): List<Concert> =
        readableDatabase.rawQuery("SELECT * FROM Concerts ORDER BY ConcertID", null)
            .use { it.toConcertList() }

    fun searchConcerts(keyword: String): List<Concert> {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return getAllConcerts()
        val pattern = "%" + trimmed
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_") + "%"
        return readableDatabase.rawQuery(
            "SELECT * FROM Concerts " +
                "WHERE Title LIKE ? ESCAPE '\\' " +
                "OR Artist LIKE ? ESCAPE '\\' " +
                "OR City LIKE ? ESCAPE '\\' " +
                "ORDER BY ConcertID",
            arrayOf(pattern, pattern, pattern)
        ).use { it.toConcertList() }
    }

    fun getConcert(concertId: Int): Concert? =
        readableDatabase.rawQuery(
            "SELECT * FROM Concerts WHERE ConcertID = ?",
            arrayOf(concertId.toString())
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toConcert() else null }

    fun createBooking(request: BookingRequest): Long? = try {
        var transactionId = -1L
        writableDatabase.transaction {
            val updatedRows = compileStatement(
                "UPDATE Concerts SET Stock = Stock - ? WHERE ConcertID = ? AND Stock >= ?"
            ).use { statement ->
                statement.bindLong(1, request.quantity.toLong())
                statement.bindLong(2, request.concertId.toLong())
                statement.bindLong(3, request.quantity.toLong())
                statement.executeUpdateDelete()
            }
            check(updatedRows == 1)
            val status = if (request.paymentMethod.needsOnlinePayment) {
                TicketStatus.WAITING_PAYMENT
            } else {
                TicketStatus.PAY_AT_VENUE
            }
            val values = ContentValues().apply {
                put("UserId", request.userId)
                put("ConcertId", request.concertId)
                put("Quantity", request.quantity)
                put("Section", request.section.name)
                put("Seats", request.seats.joinToString(SEAT_SEPARATOR))
                put("PaymentMethod", request.paymentMethod.name)
                put("Status", status.name)
                put("TicketCode", request.ticketCode)
                put("TotalPrice", request.totalPrice)
                put("CreatedAt", request.createdAt)
                put("PaymentDeadline", request.paymentDeadline)
                put("PaidAt", 0L)
                put("CheckedInAt", 0L)
            }
            transactionId = insert(TABLE_TRANSACTION, null, values)
            check(transactionId != -1L)
            request.seats.forEach { seat ->
                val seatValues = ContentValues().apply {
                    put("ConcertId", request.concertId)
                    put("Section", request.section.name)
                    put("Seat", seat)
                    put("TransactionId", transactionId)
                }
                check(insert(TABLE_BOOKED_SEAT, null, seatValues) != -1L)
            }
        }
        transactionId
    } catch (_: IllegalStateException) {
        null
    }

    fun getBookedSeats(concertId: Int, section: SeatSection): Set<String> =
        readableDatabase.rawQuery(
            "SELECT Seat FROM BookedSeat WHERE ConcertId = ? AND Section = ?",
            arrayOf(concertId.toString(), section.name)
        ).use { cursor ->
            buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
        }

    fun getTransactions(userId: Long): List<TransactionItem> {
        expireOverduePayments(System.currentTimeMillis())
        return readableDatabase.rawQuery(
            TRANSACTION_QUERY + "WHERE t.UserId = ? ORDER BY t.TransactionID DESC",
            arrayOf(userId.toString())
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.toTransactionItem()) } }
    }

    fun getTransaction(transactionId: Long): TransactionItem? {
        expireOverduePayments(System.currentTimeMillis())
        return readableDatabase.rawQuery(
            TRANSACTION_QUERY + "WHERE t.TransactionID = ?",
            arrayOf(transactionId.toString())
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toTransactionItem() else null }
    }

    fun findByTicketCode(ticketCode: String): TransactionItem? {
        expireOverduePayments(System.currentTimeMillis())
        return readableDatabase.rawQuery(
            TRANSACTION_QUERY + "WHERE t.TicketCode = ?",
            arrayOf(ticketCode)
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toTransactionItem() else null }
    }

    fun markPaid(transactionId: Long, paidAt: Long): Boolean {
        val values = ContentValues().apply {
            put("Status", TicketStatus.PAID.name)
            put("PaidAt", paidAt)
        }
        return writableDatabase.update(
            TABLE_TRANSACTION,
            values,
            "TransactionID = ? AND Status = ? AND PaymentDeadline >= ?",
            arrayOf(transactionId.toString(), TicketStatus.WAITING_PAYMENT.name, paidAt.toString())
        ) == 1
    }

    fun checkIn(transactionId: Long, checkedInAt: Long): Boolean {
        val values = ContentValues().apply {
            put("Status", TicketStatus.CHECKED_IN.name)
            put("CheckedInAt", checkedInAt)
        }
        return writableDatabase.update(
            TABLE_TRANSACTION,
            values,
            "TransactionID = ? AND Status IN (?, ?)",
            arrayOf(transactionId.toString(), TicketStatus.PAID.name, TicketStatus.PAY_AT_VENUE.name)
        ) == 1
    }

    fun cancelBooking(transactionId: Long): Boolean =
        releaseBooking(transactionId, TicketStatus.CANCELLED, listOf(TicketStatus.WAITING_PAYMENT, TicketStatus.PAY_AT_VENUE))

    fun expireOverduePayments(now: Long) {
        val overdue = readableDatabase.rawQuery(
            "SELECT TransactionID FROM \"Transaction\" WHERE Status = ? AND PaymentDeadline < ?",
            arrayOf(TicketStatus.WAITING_PAYMENT.name, now.toString())
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getLong(0)) } }
        overdue.forEach { releaseBooking(it, TicketStatus.EXPIRED, listOf(TicketStatus.WAITING_PAYMENT)) }
    }

    private fun releaseBooking(
        transactionId: Long,
        newStatus: TicketStatus,
        allowedStatuses: List<TicketStatus>
    ): Boolean = try {
        writableDatabase.transaction {
            val placeholders = allowedStatuses.joinToString(",") { "?" }
            val updated = compileStatement(
                "UPDATE \"Transaction\" SET Status = ? WHERE TransactionID = ? AND Status IN ($placeholders)"
            ).use { statement ->
                statement.bindString(1, newStatus.name)
                statement.bindLong(2, transactionId)
                allowedStatuses.forEachIndexed { index, status -> statement.bindString(index + 3, status.name) }
                statement.executeUpdateDelete()
            }
            check(updated == 1)
            execSQL(
                "UPDATE Concerts SET Stock = Stock + " +
                    "(SELECT Quantity FROM \"Transaction\" WHERE TransactionID = ?) " +
                    "WHERE ConcertID = (SELECT ConcertId FROM \"Transaction\" WHERE TransactionID = ?)",
                arrayOf(transactionId, transactionId)
            )
            delete(TABLE_BOOKED_SEAT, "TransactionId = ?", arrayOf(transactionId.toString()))
        }
        true
    } catch (_: IllegalStateException) {
        false
    }

    fun deleteTransaction(transactionId: Long): Boolean =
        writableDatabase.delete(
            TABLE_TRANSACTION,
            "TransactionID = ? AND Status IN (?, ?, ?)",
            arrayOf(
                transactionId.toString(),
                TicketStatus.CHECKED_IN.name,
                TicketStatus.CANCELLED.name,
                TicketStatus.EXPIRED.name
            )
        ) == 1

    private fun Cursor.toTransactionItem(): TransactionItem {
        val section = SeatSection.fromName(getString(getColumnIndexOrThrow("Section")))
        val seatsRaw = getString(getColumnIndexOrThrow("Seats")).orEmpty()
        return TransactionItem(
            transactionId = getLong(getColumnIndexOrThrow("TransactionID")),
            concertId = getInt(getColumnIndexOrThrow("ConcertId")),
            userId = getLong(getColumnIndexOrThrow("UserId")),
            title = getString(getColumnIndexOrThrow("Title")),
            artist = getString(getColumnIndexOrThrow("Artist")),
            venue = getString(getColumnIndexOrThrow("Venue")),
            city = getString(getColumnIndexOrThrow("City")),
            date = getString(getColumnIndexOrThrow("Date")),
            image = getString(getColumnIndexOrThrow("Image")),
            quantity = getInt(getColumnIndexOrThrow("Quantity")),
            section = section,
            seats = if (seatsRaw.isEmpty()) emptyList() else seatsRaw.split(SEAT_SEPARATOR),
            paymentMethod = PaymentMethod.fromName(getString(getColumnIndexOrThrow("PaymentMethod"))),
            status = TicketStatus.fromName(getString(getColumnIndexOrThrow("Status"))),
            ticketCode = getString(getColumnIndexOrThrow("TicketCode")).orEmpty(),
            totalPrice = getLong(getColumnIndexOrThrow("TotalPrice")),
            createdAt = getLong(getColumnIndexOrThrow("CreatedAt")),
            paymentDeadline = getLong(getColumnIndexOrThrow("PaymentDeadline")),
            paidAt = getLong(getColumnIndexOrThrow("PaidAt")),
            checkedInAt = getLong(getColumnIndexOrThrow("CheckedInAt"))
        )
    }

    private fun Cursor.toUser() = User(
        id = getLong(getColumnIndexOrThrow("UserID")),
        username = getString(getColumnIndexOrThrow("Username")),
        email = getString(getColumnIndexOrThrow("Email")),
        phoneNumber = getString(getColumnIndexOrThrow("PhoneNumber"))
    )

    private fun Cursor.toConcert() = Concert(
        id = getInt(getColumnIndexOrThrow("ConcertID")),
        title = getString(getColumnIndexOrThrow("Title")),
        artist = getString(getColumnIndexOrThrow("Artist")),
        venue = getString(getColumnIndexOrThrow("Venue")),
        city = getString(getColumnIndexOrThrow("City")),
        latitude = getDouble(getColumnIndexOrThrow("Latitude")),
        longitude = getDouble(getColumnIndexOrThrow("Longitude")),
        date = getString(getColumnIndexOrThrow("Date")),
        price = getInt(getColumnIndexOrThrow("Price")),
        image = getString(getColumnIndexOrThrow("Image")),
        description = getString(getColumnIndexOrThrow("Description")),
        stock = getInt(getColumnIndexOrThrow("Stock"))
    )

    private fun Cursor.toConcertList(): List<Concert> = buildList {
        while (moveToNext()) add(toConcert())
    }

    companion object {
        private const val DATABASE_NAME = "concertx.db"
        private const val DATABASE_VERSION = 3
        private const val SEAT_SEPARATOR = ","
        private const val BLUFF_CONCERTS_ASSET = "bluff_concerts.json"
        private const val TABLE_USERS = "Users"
        private const val TABLE_CONCERTS = "Concerts"
        private const val TABLE_TRANSACTION = "\"Transaction\""
        private const val TABLE_BOOKED_SEAT = "BookedSeat"
        private const val TRANSACTION_QUERY =
            "SELECT t.*, c.Title, c.Artist, c.Venue, c.City, c.Date, c.Image " +
                "FROM \"Transaction\" t INNER JOIN Concerts c ON c.ConcertID = t.ConcertId "

        @Volatile
        private var instance: DatabaseHelper? = null

        fun getInstance(context: Context): DatabaseHelper =
            instance ?: synchronized(this) {
                instance ?: DatabaseHelper(context.applicationContext).also { instance = it }
            }
    }
}
