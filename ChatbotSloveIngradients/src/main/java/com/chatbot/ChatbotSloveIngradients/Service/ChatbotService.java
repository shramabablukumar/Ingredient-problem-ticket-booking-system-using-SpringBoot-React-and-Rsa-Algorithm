package com.chatbot.ChatbotSloveIngradients.Service;

import com.chatbot.ChatbotSloveIngradients.Controller.RSAUtil;
import com.chatbot.ChatbotSloveIngradients.Repositary.InMemoryRepo;
import com.chatbot.ChatbotSloveIngradients.entity.Booking;
import com.chatbot.ChatbotSloveIngradients.model.ApiModels.ChatResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ChatbotService {

    private final InMemoryRepo repo;
    private final RSAUtil rsaUtil;
    private final ObjectMapper mapper = new ObjectMapper();

    public ChatbotService(InMemoryRepo repo, RSAUtil rsaUtil) {
        this.repo = repo;
        this.rsaUtil = rsaUtil;
    }

    public ChatResponse handleEncrypted(String base64Encrypted) {
        try {
            String json = rsaUtil.decryptBase64(base64Encrypted);
            JsonNode node = mapper.readTree(json);
            String text = node.has("text") ? node.get("text").asText() : json;
            return handleText(text);
        } catch (Exception e) {
            return new ChatResponse(false, "Decryption/processing failed: " + e.getMessage());
        }
    }

    public ChatResponse handleText(String text) {
        String original = text == null ? "" : text.trim();
        String t = original.toLowerCase(); // only for intent keywords

        // 1) Search trains (very simple demo)
        if (t.contains("search") || t.contains("trains from") || t.matches(".*from .* to .*")) {
            return new ChatResponse(true,
                    "Available trains: 12345 (Delhi Express), 54321 (Mumbai Special), 11111 (Bangalore Intercity)");
        }

        // 2) Availability (date)
        if (t.contains("availability") || t.contains("available on")) {
            LocalDate d = tryExtractDate(original);
            if (d == null) return new ChatResponse(true, "Please provide a date in YYYY-MM-DD to check availability.");
            return new ChatResponse(true, "Seats are available for " + d);
        }

        // 3) Booking
        if (t.contains("book") || t.contains("reserve")) {
            String train = findPatternCI(original, "(\\b\\d{4,6}\\b)");
            if (train == null) return new ChatResponse(false, "Please provide train number to book.");

            LocalDate date = tryExtractDate(original);
            if (date == null) date = LocalDate.now();

            String coach = findPatternCI(original, "\\bcoach\\s*([A-Za-z]\\d?)");
            if (coach == null) coach = "A1";

            String seatS = findPatternCI(original, "\\bseat\\s*(\\d+)");
            int seat = seatS != null ? Integer.parseInt(seatS) : 1;

            // Robust name: after 'for ' up to next number or end
            String name = null;
            String nameCandidate = findPatternCI(original, "\\bfor\\s+([A-Za-z ]+?)(?=\\s*\\d|$)");
            if (nameCandidate != null && !nameCandidate.trim().isEmpty()) {
                name = nameCandidate.trim();
            } else {
                name = "Guest";
            }

            if (repo.isSeatOccupied(train, date, coach, seat)) {
                return new ChatResponse(false, "Seat already booked.");
            }

            Booking b = new Booking(name, train, coach, seat, date);
            repo.addBooking(b);
            return new ChatResponse(true, "Booked. PNR: " + b.getPnr() + " Train: " + train + " Seat: " + seat);
        }

        // 7) UPDATE should come BEFORE generic PNR/status check!
        if (t.startsWith("update") && t.contains("pnr")) {
            // PNR only after the literal word 'pnr'
            String pnr = findPatternCI(original, "\\bpnr\\s+([A-Z0-9]{6,10})");
            // Name only after the literal word 'name'
            String newName = findPatternCI(original, "\\bname\\s+([A-Za-z ]+)(?:\\s*)$");

            if (pnr == null || newName == null) {
                return new ChatResponse(false, "Provide 'update pnr <PNR> name <NewName>'.");
            }

            Optional<Booking> ob = repo.findByPnr(pnr.toUpperCase());
            if (ob.isEmpty()) return new ChatResponse(false, "PNR not found.");

            Booking b = ob.get();
            b.setName(newName.trim());
            return new ChatResponse(true, "Updated name for " + pnr.toUpperCase() + " to " + newName.trim());
        }

        // 4) Cancel (require the word 'cancel' and extract PNR after 'cancel' or after 'pnr')
        if (t.startsWith("cancel") || t.contains(" cancel ")) {
            // Prefer PNR after 'pnr', else any token after cancel
            String pnr = findPatternCI(original, "\\bpnr\\s+([A-Z0-9]{6,10})");
            if (pnr == null) pnr = findPatternCI(original, "\\bcancel\\s+([A-Z0-9]{6,10})");
            if (pnr == null) return new ChatResponse(false, "Please provide PNR to cancel.");

            Optional<Booking> ob = repo.findByPnr(pnr.toUpperCase());
            if (ob.isEmpty()) return new ChatResponse(false, "PNR not found.");
            Booking b = ob.get();
            if ("CANCELLED".equalsIgnoreCase(b.getStatus())) {
                return new ChatResponse(false, "Already cancelled.");
            }
            b.setStatus("CANCELLED");
            return new ChatResponse(true, "Cancelled booking PNR: " + pnr.toUpperCase());
        }

        // 5) PNR status (require message starting with 'pnr' to avoid catching 'update pnr ...')
        if (t.matches("^\\s*pnr\\b.*")) {
            String pnr = findPatternCI(original, "\\bpnr\\s+([A-Z0-9]{6,10})");
            if (pnr == null) return new ChatResponse(false, "Provide PNR to check.");
            Optional<Booking> ob = repo.findByPnr(pnr.toUpperCase());
            if (ob.isEmpty()) return new ChatResponse(false, "PNR not found.");
            Booking b = ob.get();
            return new ChatResponse(true, "PNR " + pnr.toUpperCase() + " status: " + b.getStatus() + " Name: " + b.getName());
        }

        // 6) History
        if (t.contains("history") || t.contains("my bookings") || t.contains("booking history")) {
            String name = findPatternCI(original, "\\bhistory\\s+for\\s+([A-Za-z ]+)$");
            if (name == null) name = findPatternCI(original, "\\bfor\\s+([A-Za-z ]+)$");
            if (name == null) return new ChatResponse(true, "Please say 'history for <name>' to view bookings.");
            List<Booking> list = repo.findByName(name.trim());
            if (list.isEmpty()) return new ChatResponse(true, "No bookings found for " + name.trim());
            StringBuilder sb = new StringBuilder("Bookings:\n");
            for (Booking b : list) {
                sb.append(b.getPnr())
                  .append(" - ").append(b.getTrainNumber())
                  .append(" Seat: ").append(b.getSeat())
                  .append(" Status: ").append(b.getStatus())
                  .append("\n");
            }
            return new ChatResponse(true, sb.toString());
        }

        // 8) Fare
        if (t.contains("fare")) {
            String train = findPatternCI(original, "(\\b\\d{4,6}\\b)");
            if (train == null) return new ChatResponse(false, "Please provide train number for fare.");
            return new ChatResponse(true, "Fare for train " + train + " is INR 500.");
        }

//        // 9) Discount code
        if (t.contains("apply") || t.contains("code") || t.contains("coupon")) {
            // Prefer code after 'code' or 'coupon', then 'apply code', then fallback to token after 'apply'
            String code = findPatternCI(original, "\\bcode\\s+([A-Za-z0-9]{4,10})\\b");
            if (code == null) code = findPatternCI(original, "\\bcoupon\\s+([A-Za-z0-9]{4,10})\\b");
            if (code == null) code = findPatternCI(original, "\\bapply\\s+code\\s+([A-Za-z0-9]{4,10})\\b");
            if (code == null) code = findPatternCI(original, "\\bapply\\s+([A-Za-z0-9]{4,10})\\b");

            if (code == null) {
                return new ChatResponse(false, "Provide code like DISC10 (e.g. 'Apply code DISC10').");
            }

            String codeUpper = code.toUpperCase().trim();
            Optional<Integer> d = repo.getDiscount(codeUpper);
            if (d.isEmpty()) return new ChatResponse(false, "Invalid code.");
            return new ChatResponse(true, "Discount applied: " + d.get() + "% (code: " + codeUpper + ")");
        }

        // 10) RSA info
        if (t.contains("secure") || t.contains("rsa") || t.contains("encrypt")) {
            return new ChatResponse(true, "Communication is RSA-encrypted. Use the server public key to encrypt requests.");
        }

        return new ChatResponse(false,
                "Sorry, I didn't understand. Try keywords like 'book', 'cancel', 'pnr', 'history', 'fare', 'apply code'.");
    }

    private String findPatternCI(String text, String regex) {
        Pattern p = Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(text);
        if (m.find()) return m.group(1);
        return null;
    }

    private LocalDate tryExtractDate(String text) {
        Pattern p = Pattern.compile("(20\\d{2}-\\d{2}-\\d{2})");
        Matcher m = p.matcher(text);
        if (m.find()) {
            try {
                return LocalDate.parse(m.group(1));
            } catch (DateTimeParseException ignored) { }
        }
        return null;
    }
}
