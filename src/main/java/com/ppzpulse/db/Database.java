package com.ppzpulse.db;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Singleton SQLite database handler.
 */
public class Database {

    private static final String DB_FOLDER = System.getProperty("user.home") + File.separator + "PPZ_App_Data";
    private static final String DB_FILE = DB_FOLDER + File.separator + "data.db";
    private static final String JDBC_URL = "jdbc:sqlite:" + DB_FILE;

    private static Database instance;

    private Database() {
        init();
    }

    public static synchronized Database getInstance() {
        if (instance == null) {
            instance = new Database();
        }
        return instance;
    }

    private void init() {
        try {
            File folder = new File(DB_FOLDER);
            if (!folder.exists()) {
                folder.mkdirs();
            }

            try (Connection conn = getConnection();
                 Statement stmt = conn.createStatement()) {
                // Enable WAL mode for better concurrency
                stmt.execute("PRAGMA journal_mode=WAL");

                // Create schema
                createTables(stmt);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            throw new RuntimeException("Failed to initialize database", e);
        }
    }

    private void createTables(Statement stmt) throws SQLException {
        // Products table (with stock_qty)
        stmt.execute("""
            CREATE TABLE IF NOT EXISTS products (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                hsn_code TEXT,
                unit TEXT,
                gst_rate REAL NOT NULL DEFAULT 0,
                sale_price REAL NOT NULL DEFAULT 0,
                purchase_price REAL NOT NULL DEFAULT 0,
                stock_qty REAL NOT NULL DEFAULT 0,
                min_stock REAL NOT NULL DEFAULT 0,
                is_active INTEGER NOT NULL DEFAULT 1,
                created_at TEXT DEFAULT (datetime('now')),
                updated_at TEXT DEFAULT (datetime('now'))
            )
        """);

        // Customers
        stmt.execute("""
            CREATE TABLE IF NOT EXISTS customers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                gstin TEXT,
                phone TEXT,
                address TEXT,
                state_code TEXT,
                is_active INTEGER NOT NULL DEFAULT 1,
                created_at TEXT DEFAULT (datetime('now'))
            )
        """);

        // Suppliers
        stmt.execute("""
            CREATE TABLE IF NOT EXISTS suppliers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                gstin TEXT,
                phone TEXT,
                address TEXT,
                state_code TEXT,
                is_active INTEGER NOT NULL DEFAULT 1,
                created_at TEXT DEFAULT (datetime('now'))
            )
        """);

     // --- Shop settings (minimal, we'll build full Settings UI later)
        stmt.execute("""
          CREATE TABLE IF NOT EXISTS settings_shop (
            id INTEGER PRIMARY KEY CHECK (id=1),
            shop_name TEXT NOT NULL DEFAULT 'My Shop',
            gstin TEXT,
            address TEXT,
            state_code TEXT NOT NULL DEFAULT '32', -- default MH; change later in Settings
            invoice_prefix TEXT DEFAULT 'INV',
            bank_details TEXT,
            rounding_mode TEXT DEFAULT 'NEAREST'
          )
        """);
        stmt.execute("INSERT OR IGNORE INTO settings_shop(id) VALUES (1)");

        // --- Purchases (header)
        stmt.execute("""
          CREATE TABLE IF NOT EXISTS purchases (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            supplier_id INTEGER NOT NULL,
            invoice_no TEXT,
            invoice_date TEXT NOT NULL,         -- ISO-8601
            supplier_state_code TEXT,           -- snapshot
            gst_mode TEXT NOT NULL,             -- INTRA_SGST / INTRA_UTGST / INTER_IGST
            taxable_amount REAL NOT NULL DEFAULT 0,
            cgst_amount REAL NOT NULL DEFAULT 0,
            sgst_amount REAL NOT NULL DEFAULT 0,
            igst_amount REAL NOT NULL DEFAULT 0,
            utgst_amount REAL NOT NULL DEFAULT 0,
            round_off REAL NOT NULL DEFAULT 0,
            grand_total REAL NOT NULL DEFAULT 0,
            notes TEXT,
            created_at TEXT DEFAULT (datetime('now')),
            FOREIGN KEY(supplier_id) REFERENCES suppliers(id)
          )
        """);

        // --- Purchase items (lines)
        stmt.execute("""
          CREATE TABLE IF NOT EXISTS purchase_items (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            purchase_id INTEGER NOT NULL,
            product_id INTEGER NOT NULL,
            description TEXT,                   -- product name snapshot
            hsn_code TEXT,                      -- snapshot
            qty REAL NOT NULL,
            unit_cost REAL NOT NULL,
            discount_amount REAL NOT NULL DEFAULT 0,
            gst_rate REAL NOT NULL,             -- total GST %
            taxable_value REAL NOT NULL DEFAULT 0,
            cgst_rate REAL NOT NULL DEFAULT 0,
            sgst_rate REAL NOT NULL DEFAULT 0,
            igst_rate REAL NOT NULL DEFAULT 0,
            utgst_rate REAL NOT NULL DEFAULT 0,
            cgst_amount REAL NOT NULL DEFAULT 0,
            sgst_amount REAL NOT NULL DEFAULT 0,
            igst_amount REAL NOT NULL DEFAULT 0,
            utgst_amount REAL NOT NULL DEFAULT 0,
            line_total REAL NOT NULL DEFAULT 0,
            FOREIGN KEY(purchase_id) REFERENCES purchases(id),
            FOREIGN KEY(product_id) REFERENCES products(id)
          )
        """);
        
     // Ensure (supplier_id, invoice_no) is unique when invoice_no is provided
        stmt.execute("""
          CREATE UNIQUE INDEX IF NOT EXISTS ux_purchases_supplier_invoice
          ON purchases(supplier_id, invoice_no)
        """);
        
     // --- Sales (header)
        stmt.execute("""
          CREATE TABLE IF NOT EXISTS sales (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            customer_id INTEGER,                      -- nullable for cash sales
            invoice_no TEXT NOT NULL UNIQUE,
            invoice_date TEXT NOT NULL,               -- ISO-8601
            billing_name TEXT,
            billing_address TEXT,
            billing_gstin TEXT,
            billing_state_code TEXT,                  -- snapshot
            gst_mode TEXT NOT NULL,                   -- INTRA_SGST / INTRA_UTGST / INTER_IGST
            taxable_amount REAL NOT NULL DEFAULT 0,
            cgst_amount REAL NOT NULL DEFAULT 0,
            sgst_amount REAL NOT NULL DEFAULT 0,
            igst_amount REAL NOT NULL DEFAULT 0,
            utgst_amount REAL NOT NULL DEFAULT 0,
            round_off REAL NOT NULL DEFAULT 0,
            grand_total REAL NOT NULL DEFAULT 0,
            payment_mode TEXT,
            created_at TEXT DEFAULT (datetime('now')),
            FOREIGN KEY(customer_id) REFERENCES customers(id)
          )
        """);
        
     // add pdf_path if missing (ignore error if it already exists)
        try { stmt.execute("ALTER TABLE sales ADD COLUMN pdf_path TEXT"); } catch (SQLException ignore) {}


        // --- Sales items
        stmt.execute("""
          CREATE TABLE IF NOT EXISTS sale_items (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            sale_id INTEGER NOT NULL,
            product_id INTEGER,
            description TEXT NOT NULL,                -- product name snapshot
            hsn_code TEXT,
            qty REAL NOT NULL,
            unit_price REAL NOT NULL,
            discount_amount REAL NOT NULL DEFAULT 0,
            gst_rate REAL NOT NULL,                   -- total %
            taxable_value REAL NOT NULL DEFAULT 0,
            cgst_rate REAL NOT NULL DEFAULT 0,
            sgst_rate REAL NOT NULL DEFAULT 0,
            igst_rate REAL NOT NULL DEFAULT 0,
            utgst_rate REAL NOT NULL DEFAULT 0,
            cgst_amount REAL NOT NULL DEFAULT 0,
            sgst_amount REAL NOT NULL DEFAULT 0,
            igst_amount REAL NOT NULL DEFAULT 0,
            utgst_amount REAL NOT NULL DEFAULT 0,
            line_total REAL NOT NULL DEFAULT 0,
            FOREIGN KEY(sale_id) REFERENCES sales(id),
            FOREIGN KEY(product_id) REFERENCES products(id)
          )
        """);

        // Helpful indexes
        stmt.execute("CREATE INDEX IF NOT EXISTS ix_sales_date ON sales(invoice_date)");
        stmt.execute("CREATE INDEX IF NOT EXISTS ix_sale_items_sale ON sale_items(sale_id)");

        // --- Simple counters for invoice numbers
        stmt.execute("""
          CREATE TABLE IF NOT EXISTS counters (
            key TEXT PRIMARY KEY,
            last_value INTEGER NOT NULL DEFAULT 0
          )
        """);
        stmt.execute("INSERT OR IGNORE INTO counters(key,last_value) VALUES ('sales_invoice', 0)");

        stmt.execute("CREATE INDEX IF NOT EXISTS ix_sales_customer_date ON sales(customer_id, invoice_date)");
        stmt.execute("CREATE INDEX IF NOT EXISTS ix_sale_items_sale ON sale_items(sale_id)");

        
        try { stmt.execute("ALTER TABLE settings_shop ADD COLUMN address TEXT"); } catch (SQLException ignore) {}
        try { stmt.execute("ALTER TABLE settings_shop ADD COLUMN invoice_prefix TEXT"); } catch (SQLException ignore) {}
        try { stmt.execute("ALTER TABLE settings_shop ADD COLUMN bank_details TEXT"); } catch (SQLException ignore) {}
        try { stmt.execute("ALTER TABLE settings_shop ADD COLUMN rounding_mode TEXT"); } catch (SQLException ignore) {}
        
     // --- Customers: Receipts (money received)
        stmt.execute("""
          CREATE TABLE IF NOT EXISTS receipts (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            customer_id INTEGER NOT NULL,
            receipt_date TEXT NOT NULL,
            amount REAL NOT NULL CHECK(amount>=0),
            mode TEXT,
            notes TEXT,
            created_at TEXT DEFAULT (datetime('now')),
            FOREIGN KEY(customer_id) REFERENCES customers(id)
          )
        """);

        // --- Suppliers: Payments (money paid)
        stmt.execute("""
          CREATE TABLE IF NOT EXISTS payments (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            supplier_id INTEGER NOT NULL,
            payment_date TEXT NOT NULL,
            amount REAL NOT NULL CHECK(amount>=0),
            mode TEXT,
            notes TEXT,
            created_at TEXT DEFAULT (datetime('now')),
            FOREIGN KEY(supplier_id) REFERENCES suppliers(id)
          )
        """);

        // --- Opening balances (optional; 0 means none)
        // type: 'DR' or 'CR' (uppercase)
        stmt.execute("""
          CREATE TABLE IF NOT EXISTS customers_opening (
            customer_id INTEGER PRIMARY KEY,
            amount REAL NOT NULL DEFAULT 0,
            type TEXT NOT NULL DEFAULT 'DR' CHECK(type IN ('DR','CR')),
            FOREIGN KEY(customer_id) REFERENCES customers(id)
          )
        """);

        stmt.execute("""
          CREATE TABLE IF NOT EXISTS suppliers_opening (
            supplier_id INTEGER PRIMARY KEY,
            amount REAL NOT NULL DEFAULT 0,
            type TEXT NOT NULL DEFAULT 'CR' CHECK(type IN ('DR','CR')),
            FOREIGN KEY(supplier_id) REFERENCES suppliers(id)
          )
        """);

        // helpful indexes
        stmt.execute("CREATE INDEX IF NOT EXISTS ix_receipts_customer_date ON receipts(customer_id, receipt_date)");
        stmt.execute("CREATE INDEX IF NOT EXISTS ix_payments_supplier_date ON payments(supplier_id, payment_date)");
        
	     // --- Schema upgrades: ensure new columns exist ---
	
	     // Sales: payment_status (PAID / CREDIT)
	     try { stmt.execute("ALTER TABLE sales ADD COLUMN payment_status TEXT DEFAULT 'PAID'"); } catch (SQLException ignore) {}
	
	     // Purchases: payment_status (PAID / CREDIT)
	     try { stmt.execute("ALTER TABLE purchases ADD COLUMN payment_status TEXT DEFAULT 'PAID'"); } catch (SQLException ignore) {}


	  // --- Sales: Ship To snapshot
	     try { stmt.execute("ALTER TABLE sales ADD COLUMN shipto_name TEXT"); } catch (SQLException ignore) {}
	     try { stmt.execute("ALTER TABLE sales ADD COLUMN shipto_address TEXT"); } catch (SQLException ignore) {}
	     try { stmt.execute("ALTER TABLE sales ADD COLUMN shipto_state_code TEXT"); } catch (SQLException ignore) {}
	     
	  // New counters for vouchers
	     stmt.execute("INSERT OR IGNORE INTO counters(key,last_value) VALUES ('receipt_voucher', 0)");
	     stmt.execute("INSERT OR IGNORE INTO counters(key,last_value) VALUES ('payment_voucher', 0)");

	     // Add voucher_no columns (safe alter)
	     try { stmt.execute("ALTER TABLE receipts ADD COLUMN voucher_no TEXT"); } catch (SQLException ignore) {}
	     try { stmt.execute("ALTER TABLE payments ADD COLUMN voucher_no TEXT"); } catch (SQLException ignore) {}
	     
	     try { stmt.execute("ALTER TABLE receipts ADD COLUMN pdf_path TEXT"); } catch (SQLException ignore) {}
	     try { stmt.execute("ALTER TABLE payments ADD COLUMN pdf_path TEXT"); } catch (SQLException ignore) {}

         // --- Shop settings upgrades: ensure new columns exist ---
         try { stmt.execute("ALTER TABLE settings_shop ADD COLUMN receipt_prefix TEXT DEFAULT 'RCPT'"); } catch (SQLException ignore) {}
         try { stmt.execute("ALTER TABLE settings_shop ADD COLUMN payment_prefix TEXT DEFAULT 'PMT'"); } catch (SQLException ignore) {}
         
         try { stmt.execute("ALTER TABLE settings_shop ADD COLUMN backup_dir TEXT"); } catch (SQLException ignore) {}
         try { stmt.execute("ALTER TABLE settings_shop ADD COLUMN auto_backup_enabled INTEGER NOT NULL DEFAULT 1"); } catch (SQLException ignore) {}
         
      // --- Cancellation columns for audit / soft-delete ---
         try { stmt.execute("ALTER TABLE sales ADD COLUMN status TEXT DEFAULT 'ACTIVE'"); } catch (SQLException ignore) {}
         try { stmt.execute("ALTER TABLE sales ADD COLUMN cancel_reason TEXT"); } catch (SQLException ignore) {}
         try { stmt.execute("ALTER TABLE sales ADD COLUMN cancelled_at TEXT"); } catch (SQLException ignore) {}

         try { stmt.execute("ALTER TABLE purchases ADD COLUMN status TEXT DEFAULT 'ACTIVE'"); } catch (SQLException ignore) {}
         try { stmt.execute("ALTER TABLE purchases ADD COLUMN cancel_reason TEXT"); } catch (SQLException ignore) {}
         try { stmt.execute("ALTER TABLE purchases ADD COLUMN cancelled_at TEXT"); } catch (SQLException ignore) {}
         
      // inside createTables(stmt) where other try/ALTERs live:
         try { stmt.execute("ALTER TABLE settings_shop ADD COLUMN app_pin TEXT"); } catch (SQLException ignore) {}
         try { stmt.execute("ALTER TABLE settings_shop ADD COLUMN pin_enabled INTEGER NOT NULL DEFAULT 0"); } catch (SQLException ignore) {}
         try { stmt.execute("ALTER TABLE settings_shop ADD COLUMN auto_lock_minutes INTEGER NOT NULL DEFAULT 15"); } catch (SQLException ignore) {}
         try { stmt.execute("ALTER TABLE settings_shop ADD COLUMN failed_pin_attempts INTEGER NOT NULL DEFAULT 0"); } catch (SQLException ignore) {}
         
         
      // --- Add timestamp columns to keep full date+time of transactions (ISO datetime text) ---
         try { stmt.execute("ALTER TABLE sales ADD COLUMN invoice_time TEXT"); } catch (SQLException ignore) {}
         try { stmt.execute("ALTER TABLE receipts ADD COLUMN receipt_time TEXT"); } catch (SQLException ignore) {}
         try { stmt.execute("ALTER TABLE payments ADD COLUMN payment_time TEXT"); } catch (SQLException ignore) {}
         
      // try to make customer phone unique (ignore if fails)
         try { stmt.execute("CREATE UNIQUE INDEX IF NOT EXISTS ux_customers_phone ON customers(phone)"); } catch (SQLException ignore) {}

         // try to make supplier phone unique (ignore if fails)
         try { stmt.execute("CREATE UNIQUE INDEX IF NOT EXISTS ux_suppliers_phone ON suppliers(phone)"); } catch (SQLException ignore) {}
         
      // Ensure unique GSTIN for customers & suppliers
         try { stmt.execute("CREATE UNIQUE INDEX ux_customers_gstin ON customers(gstin) WHERE gstin IS NOT NULL"); } catch (SQLException ignore) {}
         try { stmt.execute("CREATE UNIQUE INDEX ux_suppliers_gstin ON suppliers(gstin) WHERE gstin IS NOT NULL"); } catch (SQLException ignore) {}
         
      // ensure sales has billing_phone snapshot
         try { stmt.execute("ALTER TABLE sales ADD COLUMN billing_phone TEXT"); } catch (SQLException ignore) {}
         
         try {
        	    stmt.execute("ALTER TABLE sales ADD COLUMN shipto_phone TEXT");
        	} catch (SQLException ignore) {}


    }

    public Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(JDBC_URL);
        try (Statement s = conn.createStatement()) {
            s.execute("PRAGMA foreign_keys=ON");
            s.execute("PRAGMA busy_timeout=5000"); // 5s
        }
        return conn;
    }

}
