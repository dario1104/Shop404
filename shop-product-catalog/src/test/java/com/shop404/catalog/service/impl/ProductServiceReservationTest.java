package com.shop404.catalog.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.shop404.catalog.dao.ProductDao;
import com.shop404.catalog.model.StockReservation;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProductServiceReservationTest {
    @Test
    void reservesRequestedQuantitiesThroughDao() {
        var dao = new ReservationDao(true);
        var service = new ProductServiceImpl(dao, null);
        var requested = List.of(new StockReservation(12, 3), new StockReservation(19, 1));

        assertTrue(service.reserveStock(requested));
        assertEquals(requested, dao.received);
    }

    @Test
    void reportsInsufficientStockWithoutTreatingItAsDatabaseFailure() {
        var service = new ProductServiceImpl(new ReservationDao(false), null);

        assertFalse(service.reserveStock(List.of(new StockReservation(12, 3))));
    }

    @Test
    void rejectsInvalidOrDuplicateReservationsBeforeDatabaseAccess() {
        var dao = new ReservationDao(true);
        var service = new ProductServiceImpl(dao, null);

        assertThrows(IllegalArgumentException.class, () -> service.reserveStock(List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> service.reserveStock(List.of(new StockReservation(12, 1), new StockReservation(12, 2))));
        assertThrows(IllegalArgumentException.class,
                () -> service.reserveStock(List.of(new StockReservation(12, 0))));
        assertTrue(dao.received == null);
    }

    private static final class ReservationDao extends ProductDao {
        private final boolean result;
        private List<StockReservation> received;

        private ReservationDao(boolean result) { this.result = result; }

        @Override public boolean reserveStock(List<StockReservation> reservations) throws SQLException {
            received = reservations;
            return result;
        }
    }
}
