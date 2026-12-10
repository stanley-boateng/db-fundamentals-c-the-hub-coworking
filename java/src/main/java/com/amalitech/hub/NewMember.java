package com.amalitech.hub;

/** A member not yet stored; the database assigns the ID. A null company means a freelancer. */
public record NewMember(Integer companyId, String fullName, String email) {

    public NewMember {
        Require.positiveIfPresent(companyId, "companyId");
        Require.text(fullName, "fullName");
        Require.text(email, "email");
    }
}
