package com.cauri.core.data.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 26: a budget covers several categories (CAU-58). Each budget of a category becomes a monthly budget named
 * after it, in its colour (coral, kept for overruns, becoming pink), holding that category alone; each suggestion
 * ignored stays ignored.
 */
internal object BudgetsMigration : Migration(startVersion = 25, endVersion = 26) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE budgets RENAME TO _old_budgets")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `budgets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `amount` INTEGER NOT NULL, `period` TEXT NOT NULL, `color` TEXT NOT NULL, " +
                "`alert` INTEGER NOT NULL, `carryOverSince` INTEGER, `suggestedAmount` INTEGER, `alertedAt` INTEGER, " +
                "`createdAt` INTEGER NOT NULL)",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `budget_categories` (`categoryId` INTEGER NOT NULL, " +
                "`budgetId` INTEGER NOT NULL, PRIMARY KEY(`categoryId`), " +
                "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`budgetId`) REFERENCES `budgets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_budget_categories_budgetId` ON `budget_categories` (`budgetId`)",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `ignored_budget_suggestions` (`categoryId` INTEGER NOT NULL, " +
                "`ignoredAt` INTEGER NOT NULL, PRIMARY KEY(`categoryId`), " +
                "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        // The budget takes its category's id, which no other budget has.
        connection.execSQL(
            "INSERT INTO budgets (id, name, amount, period, color, alert, carryOverSince, suggestedAmount, " +
                "alertedAt, createdAt) SELECT b.categoryId, c.name, b.amount, 'MONTH', " +
                "CASE c.color WHEN 'GOLD' THEN 'GOLD' WHEN 'CORAL' THEN 'PINK' WHEN 'GREEN' THEN 'GREEN' " +
                "WHEN 'NEUTRAL' THEN 'NEUTRAL' ELSE 'LAGOON' END, 0, NULL, b.suggestedAmount, NULL, b.updatedAt " +
                "FROM _old_budgets b JOIN categories c ON c.id = b.categoryId WHERE b.status = 'ACTIVE'",
        )
        connection.execSQL(
            "INSERT INTO budget_categories (categoryId, budgetId) SELECT id, id FROM budgets",
        )
        connection.execSQL(
            "INSERT INTO ignored_budget_suggestions (categoryId, ignoredAt) " +
                "SELECT categoryId, updatedAt FROM _old_budgets WHERE status = 'IGNORED'",
        )
        connection.execSQL("DROP TABLE _old_budgets")
    }
}
