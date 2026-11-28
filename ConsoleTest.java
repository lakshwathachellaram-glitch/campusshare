package campusshare;

import java.util.ArrayList;

// Console test driver: exercises the CampusShare classes without the AWT window
public class ConsoleTest {
    public static void main(String[] args) throws Exception {
        ArrayList<Resource> rs = FileStore.load();
        System.out.println("Loaded " + rs.size() + " resources:");
        for (int i = 0; i < rs.size(); i++) System.out.println(rs.get(i).display(i + 1));

        User u = new Student("LAKSHWATHA C");                       // runtime polymorphism
        System.out.println("\nRole: " + u.displayRole() + ", Name: " + u.getName());

        rs.get(1).borrow(u.getName());
        System.out.println("\nAfter borrowing:");
        System.out.println(rs.get(1).display(2));
        try {
            rs.get(1).borrow("SHAHANA C");                          // already borrowed
        } catch (ResourceNotAvailableException e) {
            System.out.println("Error: " + e.getMessage());
            AppLog.get().warning(e.getMessage());
        }
        AppLog.get().info("LAKSHWATHA C borrowed " + rs.get(1).getName());

        // two threads race for the same Laptop: synchronized borrow() lets only one win
        Resource laptop = rs.get(2);
        Runnable job = () -> {
            String t = Thread.currentThread().getName();
            try { laptop.borrow(t); System.out.println(t + " got the Laptop"); }
            catch (ResourceNotAvailableException e) { System.out.println(t + " -> " + e.getMessage()); }
        };
        Thread a = new Thread(job, "Student-A"), b = new Thread(job, "Student-B");
        a.start(); b.start(); a.join(); b.join();
        FileStore.save(rs);
    }
}
