package com.example.concertx.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import com.example.concertx.R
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
                "FOREIGN KEY(UserId) REFERENCES Users(UserID), " +
                "FOREIGN KEY(ConcertId) REFERENCES Concerts(ConcertID))"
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
        if (oldVersion < VERSION_WITH_BLUFF_CONCERTS) seedBluffConcerts(db)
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

    fun buyTickets(userId: Long, concertId: Int, quantity: Int): Boolean = try {
        writableDatabase.transaction {
            val updatedRows = compileStatement(
                "UPDATE Concerts SET Stock = Stock - ? WHERE ConcertID = ? AND Stock >= ?"
            ).use { statement ->
                statement.bindLong(1, quantity.toLong())
                statement.bindLong(2, concertId.toLong())
                statement.bindLong(3, quantity.toLong())
                statement.executeUpdateDelete()
            }
            check(updatedRows == 1)
            val values = ContentValues().apply {
                put("UserId", userId)
                put("ConcertId", concertId)
                put("Quantity", quantity)
            }
            check(insert(TABLE_TRANSACTION, null, values) != -1L)
        }
        true
    } catch (_: IllegalStateException) {
        false
    }

    fun getTransactions(userId: Long): List<TransactionItem> =
        readableDatabase.rawQuery(
            "SELECT t.TransactionID, t.ConcertId, t.Quantity, c.Title, c.Venue, c.Date, c.Image " +
                "FROM \"Transaction\" t " +
                "INNER JOIN Concerts c ON c.ConcertID = t.ConcertId " +
                "WHERE t.UserId = ? " +
                "ORDER BY t.TransactionID DESC",
            arrayOf(userId.toString())
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        TransactionItem(
                            transactionId = cursor.getLong(cursor.getColumnIndexOrThrow("TransactionID")),
                            concertId = cursor.getInt(cursor.getColumnIndexOrThrow("ConcertId")),
                            title = cursor.getString(cursor.getColumnIndexOrThrow("Title")),
                            venue = cursor.getString(cursor.getColumnIndexOrThrow("Venue")),
                            date = cursor.getString(cursor.getColumnIndexOrThrow("Date")),
                            image = cursor.getString(cursor.getColumnIndexOrThrow("Image")),
                            quantity = cursor.getInt(cursor.getColumnIndexOrThrow("Quantity"))
                        )
                    )
                }
            }
        }

    fun updateTransactionQuantity(transactionId: Long, quantity: Int): Boolean {
        val values = ContentValues().apply { put("Quantity", quantity) }
        return writableDatabase.update(
            TABLE_TRANSACTION,
            values,
            "TransactionID = ?",
            arrayOf(transactionId.toString())
        ) == 1
    }

    fun deleteTransaction(transactionId: Long): Boolean =
        writableDatabase.delete(
            TABLE_TRANSACTION,
            "TransactionID = ?",
            arrayOf(transactionId.toString())
        ) == 1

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
        private const val DATABASE_VERSION = 2
        private const val VERSION_WITH_BLUFF_CONCERTS = 2
        private const val BLUFF_CONCERTS_ASSET = "bluff_concerts.json"
        private const val TABLE_USERS = "Users"
        private const val TABLE_CONCERTS = "Concerts"
        private const val TABLE_TRANSACTION = "\"Transaction\""

        @Volatile
        private var instance: DatabaseHelper? = null

        fun getInstance(context: Context): DatabaseHelper =
            instance ?: synchronized(this) {
                instance ?: DatabaseHelper(context.applicationContext).also { instance = it }
            }
    }
}
