package com.hotel.repository;

import java.sql.*;
import java.util.*;

/** Persistence for guest reviews and demo payment records. */
public final class FeatureRepository {
    public record Review(String guest, int rating, String comment, String date) {}
    public record Payment(long reservationId, String status, String method, String date) {}
    private final Connection connection;
    public FeatureRepository(Connection connection) { this.connection = connection; }

    public void addReview(long reservationId, long guestId, int rating, String comment) {
        if (rating < 1 || rating > 5) throw new IllegalArgumentException("Choose a rating from 1 to 5");
        if (comment == null || comment.isBlank()) throw new IllegalArgumentException("Review text is required");
        if (comment.length() > 1000) throw new IllegalArgumentException("Review must be 1000 characters or less");
        try (PreparedStatement check = connection.prepareStatement(
                "SELECT 1 FROM reservations WHERE id=? AND guest_id=? AND status='CHECKED_OUT'")) {
            check.setLong(1, reservationId); check.setLong(2, guestId);
            try (ResultSet rs = check.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("A review can be added after a completed stay only");
            }
        } catch (SQLException e) { throw new RuntimeException("Could not validate reservation", e); }
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO reviews(reservation_id,guest_id,rating,comment) VALUES(?,?,?,?)")) {
            ps.setLong(1,reservationId); ps.setLong(2,guestId); ps.setInt(3,rating); ps.setString(4,comment.trim()); ps.executeUpdate();
        } catch (SQLException e) {
            if (String.valueOf(e.getMessage()).toLowerCase().contains("unique"))
                throw new IllegalArgumentException("You have already reviewed this stay");
            throw new RuntimeException("Could not save review",e);
        }
    }
    public List<Review> reviews() {
        List<Review> list = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT g.name,r.rating,r.comment,date(r.created_at) FROM reviews r JOIN guests g ON g.id=r.guest_id ORDER BY r.id DESC");
             ResultSet rs=ps.executeQuery()) {
            while(rs.next()) list.add(new Review(rs.getString(1),rs.getInt(2),rs.getString(3),rs.getString(4)));
            return list;
        } catch(SQLException e) { throw new RuntimeException("Could not load reviews",e); }
    }
    public boolean hasReview(long reservationId, long guestId) {
        try (PreparedStatement ps=connection.prepareStatement("SELECT 1 FROM reviews WHERE reservation_id=? AND guest_id=?")) {
            ps.setLong(1,reservationId); ps.setLong(2,guestId);
            try(ResultSet rs=ps.executeQuery()){return rs.next();}
        } catch(SQLException e){throw new RuntimeException(e);}
    }
    public void markPaid(long reservationId, long guestId, String method) {
        try (PreparedStatement check=connection.prepareStatement("SELECT 1 FROM reservations WHERE id=? AND guest_id=? AND status<>'CANCELLED'")) {
            check.setLong(1,reservationId); check.setLong(2,guestId);
            try(ResultSet rs=check.executeQuery()){if(!rs.next())throw new IllegalArgumentException("Reservation not found");}
        } catch(SQLException e){throw new RuntimeException(e);}
        try (PreparedStatement ps=connection.prepareStatement(
                "INSERT INTO payments(reservation_id,guest_id,status,method) VALUES(?,?,'PAID',?) " +
                "ON CONFLICT(reservation_id) DO UPDATE SET status='PAID',method=excluded.method,paid_at=CURRENT_TIMESTAMP")) {
            ps.setLong(1,reservationId); ps.setLong(2,guestId); ps.setString(3,method); ps.executeUpdate();
        } catch(SQLException e){throw new RuntimeException("Could not save payment",e);}
    }
    public String paymentStatus(long reservationId) {
        try(PreparedStatement ps=connection.prepareStatement("SELECT status FROM payments WHERE reservation_id=?")) {
            ps.setLong(1,reservationId); try(ResultSet rs=ps.executeQuery()){return rs.next()?rs.getString(1):"NOT PAID";}
        }catch(SQLException e){throw new RuntimeException(e);}
    }
}
