package com.amalitech.hub;

/** A member not yet stored; the database assigns the ID. A null company means a freelancer. */
public record NewMember(Integer companyId, String fullName, String email) {

    public NewMember {
        Require.positiveIfPresent(companyId, "companyId");
        Require.text(fullName, "fullName");
        Require.text(email, "email");
    }

    /** Leaves out name and email, so a member in a log or message exposes no personal data. */
    @Override
    public String toString() {
        return "NewMember[companyId=" + companyId + "]";
    }
}
