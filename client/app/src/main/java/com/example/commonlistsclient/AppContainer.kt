package com.example.commonlistsclient

import android.content.Context
import com.example.commonlistsclient.data.ListRepository
import com.example.commonlistsclient.data.local.AppDatabase

class AppContainer(context: Context) {

    private val database = AppDatabase.create(context)

    val listRepository = ListRepository(
        listDao = database.listDao(),
        categoryDao = database.categoryDao(),
        itemDao = database.itemDao(),
    )
}
