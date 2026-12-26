package com.anshul.dietplan.data.panchang

import java.time.LocalDate

object FestivalRegistry {
    // Major Hindu observances (2026–2027) where non-veg is commonly avoided
    private val FESTIVALS: Map<String, String> = mapOf(
        // 2026
        "2026-02-15" to "Maha Shivaratri",
        "2026-03-03" to "Holika Dahan",
        "2026-03-04" to "Holi",
        "2026-03-19" to "Chaitra Navratri Day 1",
        "2026-03-20" to "Chaitra Navratri Day 2",
        "2026-03-21" to "Chaitra Navratri Day 3",
        "2026-03-22" to "Chaitra Navratri Day 4",
        "2026-03-23" to "Chaitra Navratri Day 5",
        "2026-03-24" to "Chaitra Navratri Day 6",
        "2026-03-25" to "Chaitra Navratri Day 7",
        "2026-03-26" to "Durga Ashtami",
        "2026-03-27" to "Ram Navami",
        "2026-04-02" to "Hanuman Jayanti",
        "2026-07-29" to "Guru Purnima",
        "2026-08-28" to "Raksha Bandhan",
        "2026-09-04" to "Krishna Janmashtami",
        "2026-09-14" to "Ganesh Chaturthi",
        "2026-10-11" to "Sharad Navratri Day 1",
        "2026-10-12" to "Sharad Navratri Day 2",
        "2026-10-13" to "Sharad Navratri Day 3",
        "2026-10-14" to "Sharad Navratri Day 4",
        "2026-10-15" to "Sharad Navratri Day 5",
        "2026-10-16" to "Sharad Navratri Day 6",
        "2026-10-17" to "Sharad Navratri Day 7",
        "2026-10-18" to "Maha Ashtami",
        "2026-10-19" to "Maha Navami",
        "2026-10-20" to "Dussehra (Vijayadashami)",
        "2026-10-29" to "Karwa Chauth",
        "2026-11-08" to "Diwali (Lakshmi Puja)",
        "2026-11-24" to "Kartik Purnima",
        // 2027
        "2027-03-06" to "Maha Shivaratri",
        "2027-03-22" to "Holi",
        "2027-04-07" to "Chaitra Navratri Day 1",
        "2027-04-08" to "Chaitra Navratri Day 2",
        "2027-04-09" to "Chaitra Navratri Day 3",
        "2027-04-10" to "Chaitra Navratri Day 4",
        "2027-04-11" to "Chaitra Navratri Day 5",
        "2027-04-12" to "Chaitra Navratri Day 6",
        "2027-04-13" to "Chaitra Navratri Day 7",
        "2027-04-14" to "Chaitra Navratri Day 8",
        "2027-04-15" to "Ram Navami",
        "2027-08-25" to "Krishna Janmashtami",
        "2027-09-04" to "Ganesh Chaturthi",
        "2027-09-30" to "Sharad Navratri Day 1",
        "2027-10-01" to "Sharad Navratri Day 2",
        "2027-10-02" to "Sharad Navratri Day 3",
        "2027-10-03" to "Sharad Navratri Day 4",
        "2027-10-04" to "Sharad Navratri Day 5",
        "2027-10-05" to "Sharad Navratri Day 6",
        "2027-10-06" to "Sharad Navratri Day 7",
        "2027-10-07" to "Sharad Navratri Day 8",
        "2027-10-08" to "Sharad Navratri Day 9",
        "2027-10-09" to "Dussehra",
        "2027-10-29" to "Diwali"
    )

    fun getFestivalName(date: LocalDate): String? = FESTIVALS[date.toString()]

    fun getAllDates(): Set<String> = FESTIVALS.keys
}