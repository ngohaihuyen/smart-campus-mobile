package com.example.smart_campus.model.dto

data class User(
    val userId: String,
    val fullName: String,
    val email: String,
    val role: String, // "STUDENT", "TEACHER", "ADMIN"
    val createdAt: String
)