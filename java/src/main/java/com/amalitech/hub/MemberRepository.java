package com.amalitech.hub;

import java.util.List;
import java.util.Optional;

/** Stores and retrieves members. */
public interface MemberRepository {

    Member create(NewMember newMember);

    Optional<Member> findById(int memberId);

    /**
     * Finds a member by email, ignoring letter case.
     *
     * @throws IllegalArgumentException if the email is null or blank
     */
    Optional<Member> findByEmail(String email);

    /** Returns every member in ID order. */
    List<Member> findAll();

    /** @throws RecordNotFoundException if no member has the given ID */
    void update(Member member);

    /** @throws RecordNotFoundException if no member has the given ID */
    void delete(int memberId);
}
