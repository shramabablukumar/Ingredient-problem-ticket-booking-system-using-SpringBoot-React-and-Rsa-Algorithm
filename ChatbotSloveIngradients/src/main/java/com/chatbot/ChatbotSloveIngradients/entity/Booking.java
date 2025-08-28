package com.chatbot.ChatbotSloveIngradients.entity;

import java.time.LocalDate;
import java.util.UUID;

public class Booking {
	private final String pnr;
    private String name;
    private String trainNumber;
    private String coach;
    private int seat;
    private LocalDate date;
    private String status; // BOOKED, CANCELLED

    public Booking(String name, String trainNumber, String coach, int seat, LocalDate date) {
        this.pnr = UUID.randomUUID().toString().substring(0,8).toUpperCase();
        this.name = name;
        this.trainNumber = trainNumber;
        this.coach = coach;
        this.seat = seat;
        this.date = date;
        this.status = "BOOKED";
    }

    // getters / setters
    public String getPnr() { return pnr; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTrainNumber() { return trainNumber; }
    public String getCoach() { return coach; }
    public int getSeat() { return seat; }
    public LocalDate getDate() { return date; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}


