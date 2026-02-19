package com.dipappdevlopment.myaccount.activity;

public class DataSaveModel {

    private String email;
    private String Name;

    public DataSaveModel(String email, String name) {
        this.email = email;
        Name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getName() {
        return Name;
    }

    public void setName(String name) {
        Name = name;
    }
}
