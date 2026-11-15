package com.robigan.TheRealDex.di

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.robigan.TheRealDex.db.DexDatabase
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

fun buildSqlDriver(): SqlDriver = NativeSqliteDriver(DexDatabase.Schema, "dex.db")

actual val platformModule: Module = module {
    single { create(::buildSqlDriver) }
}
