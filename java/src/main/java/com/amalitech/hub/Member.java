package com.amalitech.hub;

/** A stored member. A null company means a freelancer. */
public record Member(int memberId, Integer companyId, String fullName, String email) {

    public Member {
        Require.positive(memberId, "memberId");
        Require.positiveIfPresent(companyId, "companyId");
        Require.text(fullName, "fullName");
        Require.text(email, "email");
    }
}
