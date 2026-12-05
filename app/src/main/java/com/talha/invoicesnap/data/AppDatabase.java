package com.talha.invoicesnap.data;

import android.content.Context;
import android.graphics.Color;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

@Database(
        entities = {Invoice.class, Category.class, LineItem.class, CorrectionLog.class, Budget.class,
                Party.class, Payment.class, Product.class, StockMovement.class, RecurringExpense.class,
                ActivityLog.class},
        version = 3,
        exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {

    public abstract InvoiceDao invoiceDao();

    public abstract CategoryDao categoryDao();

    public abstract LineItemDao lineItemDao();

    public abstract CorrectionDao correctionDao();

    public abstract BudgetDao budgetDao();

    public abstract PartyDao partyDao();

    public abstract PaymentDao paymentDao();

    public abstract ProductDao productDao();

    public abstract StockDao stockDao();

    public abstract RecurringDao recurringDao();

    public abstract ActivityDao activityDao();

    /** v1 -> v2: adds the budgets table. Existing data is kept. */
    static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `budgets` (`categoryId` TEXT NOT NULL, "
                    + "`monthlyLimit` REAL NOT NULL, PRIMARY KEY(`categoryId`))");
        }
    };

    /** v2 -> v3: business management tables and new invoice columns. Existing data is kept. */
    static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE `invoices` ADD COLUMN `type` TEXT NOT NULL DEFAULT 'PURCHASE'");
            db.execSQL("ALTER TABLE `invoices` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'PAID'");
            db.execSQL("ALTER TABLE `invoices` ADD COLUMN `paidAmount` REAL NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE `invoices` ADD COLUMN `dueDate` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE `invoices` ADD COLUMN `partyId` TEXT");
            db.execSQL("ALTER TABLE `line_items` ADD COLUMN `productId` TEXT");
            db.execSQL("CREATE TABLE IF NOT EXISTS `parties` (`id` TEXT NOT NULL, `userId` TEXT, `type` TEXT, "
                    + "`name` TEXT, `phone` TEXT, `address` TEXT, `notes` TEXT, `createdAt` INTEGER NOT NULL, "
                    + "`updatedAt` INTEGER NOT NULL, `synced` INTEGER NOT NULL, PRIMARY KEY(`id`))");
            db.execSQL("CREATE TABLE IF NOT EXISTS `payments` (`id` TEXT NOT NULL, `userId` TEXT, `invoiceId` TEXT, "
                    + "`partyId` TEXT, `amount` REAL NOT NULL, `date` INTEGER NOT NULL, `note` TEXT, "
                    + "`createdAt` INTEGER NOT NULL, `synced` INTEGER NOT NULL, PRIMARY KEY(`id`))");
            db.execSQL("CREATE TABLE IF NOT EXISTS `products` (`id` TEXT NOT NULL, `userId` TEXT, `name` TEXT, "
                    + "`sku` TEXT, `barcode` TEXT, `category` TEXT, `unit` TEXT, `reorderLevel` REAL NOT NULL, "
                    + "`purchasePrice` REAL NOT NULL, `sellingPrice` REAL NOT NULL, `createdAt` INTEGER NOT NULL, "
                    + "`updatedAt` INTEGER NOT NULL, `synced` INTEGER NOT NULL, PRIMARY KEY(`id`))");
            db.execSQL("CREATE TABLE IF NOT EXISTS `stock_movements` (`id` TEXT NOT NULL, `userId` TEXT, "
                    + "`productId` TEXT, `type` TEXT, `qty` REAL NOT NULL, `unitPrice` REAL NOT NULL, "
                    + "`invoiceId` TEXT, `note` TEXT, `date` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, "
                    + "`synced` INTEGER NOT NULL, PRIMARY KEY(`id`))");
            db.execSQL("CREATE TABLE IF NOT EXISTS `recurring_expenses` (`id` TEXT NOT NULL, `userId` TEXT, "
                    + "`title` TEXT, `amount` REAL NOT NULL, `categoryId` TEXT, `dayOfMonth` INTEGER NOT NULL, "
                    + "`active` INTEGER NOT NULL, `lastRunTag` TEXT, `createdAt` INTEGER NOT NULL, "
                    + "`synced` INTEGER NOT NULL, PRIMARY KEY(`id`))");
            db.execSQL("CREATE TABLE IF NOT EXISTS `activity_log` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`userId` TEXT, `action` TEXT, `description` TEXT, `createdAt` INTEGER NOT NULL)");
        }
    };

    private static volatile AppDatabase instance;

    public static AppDatabase get(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                                    context.getApplicationContext(), AppDatabase.class, "invoicesnap.db")
                            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                            .addCallback(new RoomDatabase.Callback() {
                                @Override
                                public void onCreate(@NonNull SupportSQLiteDatabase db) {
                                    super.onCreate(db);
                                    seedCategories(db);
                                }
                            })
                            .build();
                }
            }
        }
        return instance;
    }

    private static void seedCategories(SupportSQLiteDatabase db) {
        String[][] defaults = {
                {"cat_food", "Food & Dining", "#EF6C00"},
                {"cat_groceries", "Groceries", "#43A047"},
                {"cat_transport", "Transport & Fuel", "#1E88E5"},
                {"cat_utilities", "Utilities & Bills", "#8E24AA"},
                {"cat_shopping", "Shopping", "#D81B60"},
                {"cat_health", "Health & Pharmacy", "#E53935"},
                {"cat_office", "Office & Software", "#00897B"},
                {Category.OTHER_ID, "Other", "#757575"}
        };
        for (String[] c : defaults) {
            db.execSQL("INSERT INTO categories (id, name, color, isDefault) VALUES (?, ?, ?, 1)",
                    new Object[]{c[0], c[1], Color.parseColor(c[2])});
        }
    }
}
