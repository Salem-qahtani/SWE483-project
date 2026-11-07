package com.ksu.swe483.vitrine.util

// Supabase project provided by the instructor.
const val BASE_URL = "https://hbbrfjspweksdqpoplci.supabase.co/"   // trailing slash required by Retrofit

// Public "anon" key. It is meant to be shipped inside apps, so it's safe to commit.
// What a user can see is enforced on the server by Row Level Security, not by this key.
const val ANON_KEY = "sb_publishable_3QVoVl_xzWQf5hVkIy7_HQ_xXB_e7tH"

// Sent at registration so the new account joins our group's vitrine.
const val GROUP_CODE = "GRP01"   // TODO: replace once the instructor assigns our group
