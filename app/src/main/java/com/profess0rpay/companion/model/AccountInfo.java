package com.profess0rpay.companion.model;

import java.util.ArrayList;
import java.util.List;

public class AccountInfo {
    private String fullName;
    private String email;
    private String brandLogo;
    private int storedCount;
    private int usedCount;
    private int errorCount;
    private List<TransactionItem> storedList = new ArrayList<>();
    private List<TransactionItem> usedList = new ArrayList<>();
    private List<TransactionItem> errorList = new ArrayList<>();

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getBrandLogo() { return brandLogo; }
    public void setBrandLogo(String brandLogo) { this.brandLogo = brandLogo; }

    public int getStoredCount() { return storedCount; }
    public void setStoredCount(int storedCount) { this.storedCount = storedCount; }

    public int getUsedCount() { return usedCount; }
    public void setUsedCount(int usedCount) { this.usedCount = usedCount; }

    public int getErrorCount() { return errorCount; }
    public void setErrorCount(int errorCount) { this.errorCount = errorCount; }

    public List<TransactionItem> getStoredList() { return storedList; }
    public void setStoredList(List<TransactionItem> storedList) { this.storedList = storedList; }

    public List<TransactionItem> getUsedList() { return usedList; }
    public void setUsedList(List<TransactionItem> usedList) { this.usedList = usedList; }

    public List<TransactionItem> getErrorList() { return errorList; }
    public void setErrorList(List<TransactionItem> errorList) { this.errorList = errorList; }
}
