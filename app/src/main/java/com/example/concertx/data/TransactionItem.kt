package com.example.concertx.data

data class TransactionItem(
    val transactionId: Long,
    val concertId: Int,
    val title: String,
    val venue: String,
    val date: String,
    val image: String,
    val quantity: Int
)
