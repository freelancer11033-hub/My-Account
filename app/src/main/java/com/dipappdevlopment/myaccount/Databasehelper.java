package com.dipappdevlopment.myaccount;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import androidx.annotation.Nullable;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class Databasehelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "my_dataBase";
    private static final int DB_VERSiON = 1;



    public Databasehelper(Context context) {
        super(context, DB_NAME, null, DB_VERSiON);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {

        db.execSQL("create table noteTable(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, body TEXT, time TEXT)");
        db.execSQL("create table homeBook(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,number INTEGER, time TEXT)");
        db.execSQL("create table cashIn(id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER, amount INTEGER, reason TEXT,pmethod TEXT,category TEXT, time TEXT, FOREIGN KEY (user_id) REFERENCES homeBook(id)) ");
        db.execSQL("create table cashOut(id INTEGER PRIMARY KEY AUTOINCREMENT,user_id INTEGER, amount INTEGER, reason TEXT,pmethod TEXT,category TEXT, time TEXT, FOREIGN KEY (user_id) REFERENCES homeBook(id)) ");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {

        db.execSQL("drop table if exists noteTable");
        db.execSQL("drop table if exists homeBook");
        db.execSQL("drop table if exists cashIn");
        db.execSQL("drop table if exists cashOut");
        //db.execSQL("drop table if exists cashOut");
    }

    //===== Note activity ===========
    public void InsertNoteData(String title, String body) {

        //Date currentTime = Calendar.getInstance().getTime();
        //String dateFormat = DateFormat.getDateInstance().format(currentTime.getTime());

        Calendar calendar = Calendar.getInstance();
        SimpleDateFormat sf = new SimpleDateFormat("hh:mm a  dd-MMM-yyyy, EEEE");
        String time = sf.format(calendar.getTime());

        SQLiteDatabase sqLiteDatabase = this.getWritableDatabase();
        ContentValues convel = new ContentValues();
        convel.put("title",title );
        convel.put("body",body );
        convel.put("time", time);
        sqLiteDatabase.insert("noteTable", null, convel);

    }

    public Cursor getNoteData() {
        SQLiteDatabase sqLiteDatabase = this.getReadableDatabase();
        Cursor cursor = sqLiteDatabase.rawQuery("select * from noteTable ORDER BY id DESC", null);
        return cursor;
    }

    public void DeleteNoteItem(String id) {
        SQLiteDatabase sqLiteDatabase = this.getWritableDatabase();
        sqLiteDatabase.execSQL("delete from noteTable where id like "+ id);
    }

    public boolean UpdateNoteData(String row_id, String title, String body) {
        SQLiteDatabase sqLiteDatabase = this.getWritableDatabase();
        ContentValues convel = new ContentValues();
        convel.put("id",row_id );
        convel.put("title",title );
        convel.put("body",body );

        sqLiteDatabase.update("noteTable", convel, " id = ?", new String[]{row_id});

        return true;
    }
    //******************** Note End ****************************************************

    //*************** Home Start **********************************************************

    public void insertHBookData(String title) {
        Calendar calendar = Calendar.getInstance();
        SimpleDateFormat sf = new SimpleDateFormat("hh:mm a dd-MMM-yyyy, EEEE");
        String dateTime = sf.format(calendar.getTime());

        SQLiteDatabase sqLiteDatabase = this.getWritableDatabase();

        ContentValues convel = new ContentValues();
        convel.put("title",title);
        convel.put("time",dateTime);

        sqLiteDatabase.insert("homeBook", null, convel);

    }

    public Cursor getHomeBookData() {
        SQLiteDatabase sqLiteDatabase = this.getReadableDatabase();
        Cursor cursorTow = sqLiteDatabase.rawQuery("select * from homeBook ORDER BY id DESC", null);
        return cursorTow;
    }

    public void deleteUser(int userId) {
        SQLiteDatabase sqLiteDatabase = this.getWritableDatabase();

        // প্রথমে cashIn এবং cashOut টেবিল থেকে ইউজারের সমস্ত রেকর্ড ডিলিট
        sqLiteDatabase.delete("cashIn", "user_id = ?", new String[]{String.valueOf(userId)});
        sqLiteDatabase.delete("cashOut", "user_id = ?", new String[]{String.valueOf(userId)});

        // তারপর homeBook টেবিল থেকে ইউজার ডিলিট করা
        sqLiteDatabase.delete("homeBook", "id = ?", new String[]{String.valueOf(userId)});

        sqLiteDatabase.close();
    }




//********** CashIn Start coding ****************************************

    public void InsertTrangactionData( int userIds, String amount, String reason, String pmethod, String category) {

        Calendar calendar = Calendar.getInstance();
        SimpleDateFormat sf = new SimpleDateFormat("yyyy-MMM-dd HH:mm:ss a");
        String time = sf.format(calendar.getTime());

        SQLiteDatabase sqLiteDatabase = this.getWritableDatabase();
        ContentValues convel = new ContentValues();
        convel.put("user_id",userIds );
        convel.put("amount",amount );
        convel.put("reason",reason );
        convel.put("pmethod",pmethod );
        convel.put("category",category );
        convel.put("time", time);
        sqLiteDatabase.insert("cashIn", null, convel);

    }




//*********** CashOut Start coding ***************************

    public void InsertCashOutData(int userIds,String amount, String reason, String pmethod, String category) {

        Calendar calendar = Calendar.getInstance();
        SimpleDateFormat sf = new SimpleDateFormat("yyyy-MMM-dd HH:mm:ss a");
        String time = sf.format(calendar.getTime());

        SQLiteDatabase sqLiteDatabase = this.getWritableDatabase();
        ContentValues convel = new ContentValues();

        convel.put("user_id",userIds );
        convel.put("amount",amount );
        convel.put("reason",reason );
        convel.put("pmethod",pmethod );
        convel.put("category",category );
        convel.put("time", time);
        sqLiteDatabase.insert("cashOut", null, convel);

    }


    public Cursor getCashOutData(int userId) {
        SQLiteDatabase sqLiteDatabase = this.getReadableDatabase();
        Cursor cursor = sqLiteDatabase.rawQuery("select * from cashOut WHERE user_id = ? ORDER BY id DESC", new String[]{String.valueOf(userId)});
        return cursor;
    }


    public Cursor getAllData(int userId) {
        SQLiteDatabase sqLiteDatabase = this.getReadableDatabase();

        // user_id ফিল্টার করা হচ্ছে cashIn এবং cashOut টেবিলে
        Cursor cursor = sqLiteDatabase.rawQuery(
                "SELECT 'income' AS type, * FROM cashIn WHERE user_id = ? " +
                        "UNION ALL " +
                        "SELECT 'expense' AS type, * FROM cashOut WHERE user_id = ? " +
                        "ORDER BY time DESC",
                new String[]{String.valueOf(userId), String.valueOf(userId)}
        );

        return cursor;
    }

    public Cursor ShowAllData() {
        SQLiteDatabase sqLiteDatabase = this.getReadableDatabase();

        // user_id ফিল্টার করা হচ্ছে cashIn এবং cashOut টেবিলে
        Cursor cursor = sqLiteDatabase.rawQuery(
                "SELECT 'income' AS type, * FROM cashIn " +
                        "UNION ALL " +
                        "SELECT 'expense' AS type, * FROM cashOut " +
                        "ORDER BY time DESC",null
        );

        return cursor;
    }




}
