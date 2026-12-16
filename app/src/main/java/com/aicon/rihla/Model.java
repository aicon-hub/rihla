package com.aicon.rihla;

import java.util.ArrayList;
import java.util.List;

public class Model {
    public static class Member {
        public String id;
        public String name;
        /** For a trip with a per-head collection: has this person paid their share in. */
        public boolean paid;
        public Member(String id, String name) { this.id = id; this.name = name; }
    }

    /** One day of a bundled itinerary. */
    public static class PlanDay {
        public int day;
        public String label = "", route = "", drive = "", stay = "", prayer = "", food = "";
        public int km;
    }

    /** One line of the day's timeline: a stop, a prayer, a drive leg, a meal or a night stop. */
    public static class PlanItem {
        public int day;
        public String time = "", kind = "", title = "", note = "", map = "";
    }

    public static class Split {
        public String memberId;
        public long cents;
        public Split(String memberId, long cents) { this.memberId = memberId; this.cents = cents; }
    }

    public static class Expense {
        public String id;
        public String title;
        public long cents;
        public String payerId;
        public long date;
        public String category;
        public List<Split> splits = new ArrayList<>();
    }

    public static class Settlement {
        public String id;
        public String fromId;
        public String toId;
        public long cents;
        public long date;
    }

    public static class Trip {
        public String id;
        public String name;
        public String destination = "";
        public String currency;
        public long createdAt;
        public long startDate;
        public long endDate;
        public double lat;
        public double lon;
        public String geoName = "";
        /** Bundled itinerary this trip was created from, empty for a hand-made trip. */
        public String planId = "";
        /** What each traveller is expected to put into the common fund, in cents. */
        public long perHeadCents;
        /** How many people are on the trip; 0 when it is not set. */
        public int partySize;
        public List<PlanDay> planDays = new ArrayList<>();
        public List<PlanItem> planItems = new ArrayList<>();
        public List<Member> members = new ArrayList<>();
        public List<Expense> expenses = new ArrayList<>();
        public List<Settlement> settlements = new ArrayList<>();

        public Member member(String id) {
            for (Member m : members) if (m.id.equals(id)) return m;
            return null;
        }

        public String memberName(String id) {
            Member m = member(id);
            return m == null ? "?" : m.name;
        }

        public long totalSpent() {
            long t = 0;
            for (Expense e : expenses) t += e.cents;
            return t;
        }
    }
}
