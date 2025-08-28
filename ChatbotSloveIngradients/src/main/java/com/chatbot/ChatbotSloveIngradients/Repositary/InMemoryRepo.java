package com.chatbot.ChatbotSloveIngradients.Repositary;


import org.springframework.stereotype.Repository;

import com.chatbot.ChatbotSloveIngradients.entity.Booking;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple in-memory repository for trains, bookings, PNR index, and discount codes.
 */
@Repository
public class InMemoryRepo {
    // map of trainNumber -> list of dates when it runs (simple)
    private final Map<String, String> trainNames = new HashMap<>();
    // seat occupancy map: train|date|coach|seat -> pnr
    private final Set<String> occupied = ConcurrentHashMap.newKeySet();
    // pnr -> booking
    private final Map<String, Booking> bookings = new ConcurrentHashMap<>();
    // simple discount store
    private final Map<String, Integer> discounts = new HashMap<>();

    public InMemoryRepo() {
        // seed some trains
        trainNames.put("12345", "Delhi Express");
        trainNames.put("54321", "Mumbai Special");
        trainNames.put("11111", "Bangalore Intercity");

        // discounts
        discounts.put("DISC10", 10);
        discounts.put("FEST50", 50);
    }

    public Optional<String> getTrainName(String trainNo) {
        return Optional.ofNullable(trainNames.get(trainNo));
    }

    public boolean isSeatOccupied(String train, LocalDate date, String coach, int seat) {
        String key = key(train, date, coach, seat);
        return occupied.contains(key);
    }

    public synchronized boolean occupySeat(String train, LocalDate date, String coach, int seat, String pnr) {
        String key = key(train, date, coach, seat);
        if (occupied.contains(key)) return false;
        occupied.add(key);
        bookings.put(pnr, new Booking("", train, coach, seat, date)); // placeholder reapplied in service
        return true;
    }

    public void addBooking(Booking b) {
        bookings.put(b.getPnr(), b);
        occupied.add(key(b.getTrainNumber(), b.getDate(), b.getCoach(), b.getSeat()));
    }

    public Optional<Booking> findByPnr(String pnr) {
        return Optional.ofNullable(bookings.get(pnr));
    }

    public List<Booking> findByName(String name) {
        List<Booking> r = new ArrayList<>();
        for (Booking b : bookings.values()) {
            if (b.getName().equalsIgnoreCase(name)) r.add(b);
        }
        return r;
    }

    public Optional<Integer> getDiscount(String code) {
        return Optional.ofNullable(discounts.get(code));
    }

    private String key(String train, LocalDate date, String coach, int seat) {
        return train + "|" + date.toString() + "|" + coach + "|" + seat;
    }
}
