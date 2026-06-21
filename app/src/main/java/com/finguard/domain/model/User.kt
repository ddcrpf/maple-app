package com.finguard.domain.model

import com.google.firebase.Timestamp

data class User(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val createdAt: Timestamp = Timestamp.now(),
    val salary: Number = 65000,
    val salaryDay: Int = 29,
    val city: String = "Gurgaon",
    val currency: String = "INR",
    val onboardingComplete: Boolean = false
)
