package com.atharva.frontline.security;

import com.atharva.frontline.enums.RoleType;

public enum AccountType {
    CUSTOMER, EMPLOYEE;

    public boolean accepts(RoleType role) {
        return role != null && (this == CUSTOMER ? role == RoleType.CUSTOMER : role != RoleType.CUSTOMER);
    }
}
