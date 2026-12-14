package com.example.keepassapp.data.model

data class KeePassEntry(
    val uuid: String,
    val title: String,
    val username: String,
    val password: String,
    val url: String,
    val notes: String,
    val groupName: String,
)

data class KeePassGroup(
    val uuid: String,
    val name: String,
    val entries: List<KeePassEntry>,
    val subGroups: List<KeePassGroup>,
)
