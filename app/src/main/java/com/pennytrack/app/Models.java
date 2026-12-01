package com.pennytrack.app;

/** Simple data holders. type is always "debit" or "credit". */
public class Models {
    public static class Txn {
        public String id, type, account, categoryId, categoryName, description, date; // date = yyyy-MM-dd
        public double amount;
    }
    public static class Category {
        public String id, type, name, icon;
        public double budget;
    }
    public static class Budget {
        public String id, categoryId, categoryName, month; // month = yyyy-MM
        public double amount;
    }
    public static class Note {
        public String id, title, message;
        public long time;
        public boolean read;
    }
}
