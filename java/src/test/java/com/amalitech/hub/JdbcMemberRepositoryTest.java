package com.amalitech.hub;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@RequiresTestDatabase
class JdbcMemberRepositoryTest {

    private static final int UNKNOWN_ID = 999;

    @BeforeEach
    void rebuildDatabase() {
        TestDatabase.rebuild();
    }

    @Test
    void create_ReturnsMemberWithGeneratedIdAndGivenDetails() {
        JdbcMemberRepository sut = newRepository();

        Member result = sut.create(new NewMember(null, "Ama Mensah", "ama@example.com"));

        assertAll(
                () -> assertTrue(result.memberId() > 0),
                () -> assertEquals("Ama Mensah", result.fullName()),
                () -> assertEquals("ama@example.com", result.email()));
    }

    @Test
    void findById_ReturnsCreatedMember() {
        JdbcMemberRepository sut = newRepository();
        Member created = sut.create(new NewMember(null, "Ama Mensah", "ama@example.com"));

        Optional<Member> result = sut.findById(created.memberId());

        assertEquals(Optional.of(created), result);
    }

    @Test
    void findById_ReturnsEmpty_WhenIdUnknown() {
        JdbcMemberRepository sut = newRepository();

        Optional<Member> result = sut.findById(UNKNOWN_ID);

        assertEquals(Optional.empty(), result);
    }

    @Test
    void findByEmail_FindsMember_WhenLetterCaseDiffers() {
        JdbcMemberRepository sut = newRepository();
        Member created = sut.create(new NewMember(null, "Ama Mensah", "ama@example.com"));

        Optional<Member> result = sut.findByEmail("AMA@example.com");

        assertEquals(Optional.of(created), result);
    }

    @Test
    void findByEmail_ReturnsEmpty_WhenNoMemberHasTheEmail() {
        JdbcMemberRepository sut = newRepository();
        sut.create(new NewMember(null, "Ama Mensah", "ama@example.com"));

        Optional<Member> result = sut.findByEmail("kofi@example.com");

        assertEquals(Optional.empty(), result);
    }

    @Test
    void findAll_ReturnsEveryMemberInIdOrder() {
        JdbcMemberRepository sut = newRepository();
        Member first = sut.create(new NewMember(null, "Ama Mensah", "ama@example.com"));
        Member second = sut.create(new NewMember(null, "Kofi Boateng", "kofi@example.com"));

        List<Member> result = sut.findAll();

        assertEquals(List.of(first, second), result);
    }

    @Test
    void create_StoresNoCompany_WhenMemberIsFreelancer() {
        JdbcMemberRepository sut = newRepository();
        Member created = sut.create(new NewMember(null, "Ama Mensah", "ama@example.com"));

        Member result = sut.findById(created.memberId()).orElseThrow();

        assertNull(result.companyId());
    }

    @Test
    void create_StoresCompany_WhenCompanyGiven() {
        JdbcMemberRepository sut = newRepository();
        int companyId = TestDatabase.insertCompany("Volta Labs");
        Member created = sut.create(new NewMember(companyId, "Ama Mensah", "ama@example.com"));

        Member result = sut.findById(created.memberId()).orElseThrow();

        assertEquals(companyId, result.companyId());
    }

    @Test
    void update_ChangesStoredDetails() {
        JdbcMemberRepository sut = newRepository();
        Member created = sut.create(new NewMember(null, "Ama Mensah", "ama@example.com"));
        Member changed = new Member(created.memberId(), null, "Ama Owusu", "ama.owusu@example.com");

        sut.update(changed);

        assertEquals(Optional.of(changed), sut.findById(created.memberId()));
    }

    @Test
    void update_Throws_WhenIdUnknown() {
        JdbcMemberRepository sut = newRepository();
        Member unknown = new Member(UNKNOWN_ID, null, "Nobody", "nobody@example.com");

        assertThrows(RecordNotFoundException.class, () -> sut.update(unknown));
    }

    @Test
    void delete_RemovesMember() {
        JdbcMemberRepository sut = newRepository();
        Member created = sut.create(new NewMember(null, "Ama Mensah", "ama@example.com"));

        sut.delete(created.memberId());

        assertEquals(Optional.empty(), sut.findById(created.memberId()));
    }

    @Test
    void delete_Throws_WhenIdUnknown() {
        JdbcMemberRepository sut = newRepository();

        assertThrows(RecordNotFoundException.class, () -> sut.delete(UNKNOWN_ID));
    }

    @Test
    void delete_IsRefused_WhenMemberHasBookings() {
        int staffId = TestDatabase.insertStaff("Test Staff");
        ConnectionSource connections =
                new StaffConnectionSource(TestDatabase.dataSource(), staffId);
        JdbcMemberRepository sut = new JdbcMemberRepository(connections);
        Member booker = sut.create(new NewMember(null, "Ama Mensah", "ama@example.com"));
        int roomId = TestDatabase.insertResource("Room B", "ROOM");
        new JdbcBookingRepository(connections).create(
                new NewBooking(booker.memberId(), roomId, LocalDateTime.of(2025, 3, 3, 10, 0)));

        DataAccessException result = assertThrows(DataAccessException.class,
                () -> sut.delete(booker.memberId()));

        assertAll(
                () -> assertEquals(DataAccessException.class, result.getClass()),
                () -> assertTrue(sut.findById(booker.memberId()).isPresent()));
    }

    @Test
    void findByEmail_Throws_WhenEmailBlank() {
        JdbcMemberRepository sut = newRepository();

        assertThrows(IllegalArgumentException.class, () -> sut.findByEmail(" "));
    }

    @Test
    void create_ThrowsPlainDataAccessException_WhenEmailTakenInOtherCase() {
        JdbcMemberRepository sut = newRepository();
        sut.create(new NewMember(null, "Ama Mensah", "ama@example.com"));
        NewMember duplicate = new NewMember(null, "Ama Again", "AMA@example.com");

        DataAccessException result = assertThrows(DataAccessException.class,
                () -> sut.create(duplicate));

        assertEquals(DataAccessException.class, result.getClass());
    }

    private static JdbcMemberRepository newRepository() {
        int staffId = TestDatabase.insertStaff("Test Staff");
        return new JdbcMemberRepository(
                new StaffConnectionSource(TestDatabase.dataSource(), staffId));
    }
}
