package com.amalitech.hub;

/** A stored member. A null company means a freelancer. */
public record Member(int memberId, Integer companyId, String fullName, String email) {

    public Member {
        Require.positive(memberId, "memberId");
        Require.positiveIfPresent(companyId, "companyId");
        Require.text(fullName, "fullName");
        Require.text(email, "email");
    }

    /** Leaves out name and email, so a member in a log or message exposes no personal data. */
    @Override
    public String toString() {
        return "Member[memberId=" + memberId + "]";
    }
}
