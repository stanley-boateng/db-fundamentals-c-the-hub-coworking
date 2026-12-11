package com.amalitech.hub;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Member storage in PostgreSQL over plain JDBC, using parameterised statements only. */
public final class JdbcMemberRepository implements MemberRepository {

    private static final String INSERT_MEMBER = """
            INSERT INTO member (company_id, full_name, email)
            VALUES (?, ?, ?)
            RETURNING member_id, company_id, full_name, email""";
    private static final String SELECT_BY_ID = """
            SELECT member_id, company_id, full_name, email
            FROM member
            WHERE member_id = ?""";
    private static final String SELECT_BY_EMAIL = """
            SELECT member_id, company_id, full_name, email
            FROM member
            WHERE email = ?::citext""";
    private static final String SELECT_ALL = """
            SELECT member_id, company_id, full_name, email
            FROM member
            ORDER BY member_id""";
    private static final String UPDATE_MEMBER = """
            UPDATE member
            SET company_id = ?, full_name = ?, email = ?
            WHERE member_id = ?""";
    private static final String DELETE_MEMBER = "DELETE FROM member WHERE member_id = ?";

    private final ConnectionSource connections;

    public JdbcMemberRepository(ConnectionSource connections) {
        this.connections = Objects.requireNonNull(connections, "connections");
    }

    @Override
    public Member create(NewMember newMember) {
        Objects.requireNonNull(newMember, "newMember");
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(INSERT_MEMBER)) {
            statement.setObject(1, newMember.companyId(), Types.INTEGER);
            statement.setString(2, newMember.fullName());
            statement.setString(3, newMember.email());
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new DataAccessException("Insert returned no row");
                }
                return toMember(rows);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not create member", e);
        }
    }

    @Override
    public Optional<Member> findById(int memberId) {
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(SELECT_BY_ID)) {
            statement.setInt(1, memberId);
            return singleMember(statement);
        } catch (SQLException e) {
            throw new DataAccessException("Could not read member " + memberId, e);
        }
    }

    @Override
    public Optional<Member> findByEmail(String email) {
        Require.text(email, "email");
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(SELECT_BY_EMAIL)) {
            statement.setString(1, email);
            return singleMember(statement);
        } catch (SQLException e) {
            throw new DataAccessException("Could not look up a member by email", e);
        }
    }

    @Override
    public List<Member> findAll() {
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(SELECT_ALL);
             ResultSet rows = statement.executeQuery()) {
            List<Member> members = new ArrayList<>();
            while (rows.next()) {
                members.add(toMember(rows));
            }
            return List.copyOf(members);
        } catch (SQLException e) {
            throw new DataAccessException("Could not read members", e);
        }
    }

    @Override
    public void update(Member member) {
        Objects.requireNonNull(member, "member");
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(UPDATE_MEMBER)) {
            statement.setObject(1, member.companyId(), Types.INTEGER);
            statement.setString(2, member.fullName());
            statement.setString(3, member.email());
            statement.setInt(4, member.memberId());
            requireOneRowChanged(statement.executeUpdate(), member.memberId());
        } catch (SQLException e) {
            throw new DataAccessException("Could not update member " + member.memberId(), e);
        }
    }

    @Override
    public void delete(int memberId) {
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(DELETE_MEMBER)) {
            statement.setInt(1, memberId);
            requireOneRowChanged(statement.executeUpdate(), memberId);
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete member " + memberId, e);
        }
    }

    private static void requireOneRowChanged(int changedRows, int memberId) {
        if (changedRows == 0) {
            throw new RecordNotFoundException("No member with id " + memberId);
        }
    }

    private static Optional<Member> singleMember(PreparedStatement statement)
            throws SQLException {
        try (ResultSet rows = statement.executeQuery()) {
            return rows.next() ? Optional.of(toMember(rows)) : Optional.empty();
        }
    }

    private static Member toMember(ResultSet rows) throws SQLException {
        return new Member(
                rows.getInt("member_id"),
                rows.getObject("company_id", Integer.class),
                rows.getString("full_name"),
                rows.getString("email"));
    }
}
