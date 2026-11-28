package campusshare;                               // 1. PACKAGE

import java.awt.*;                                 // 2. AWT
import java.awt.event.*;                           // 3. EVENT HANDLING
import java.io.*;                                  // 4. FILE I/O
import java.util.ArrayList;                        // 5. COLLECTIONS
import java.util.HashMap;
import java.util.logging.*;                        // 6. LOGGING

// ---------- INTERFACE ----------
interface Borrowable {
    void borrow(String by) throws ResourceNotAvailableException;
    void giveBack();
}

// ---------- CUSTOM EXCEPTION ----------
class ResourceNotAvailableException extends Exception {
    ResourceNotAvailableException(String message) { super(message); }
}

// ---------- INHERITANCE + POLYMORPHISM (overriding) ----------
class User {
    private String name;                           // ENCAPSULATION
    User(String name) { this.name = name; }
    public String getName() { return name; }
    String displayRole() { return "User"; }
}

class Student extends User {
    Student(String name) { super(name); }
    @Override String displayRole() { return "Student"; }
}

// ---------- LOGGING helper ----------
class AppLog {
    private static Logger logger;
    static synchronized Logger get() {
        if (logger == null) {
            logger = Logger.getLogger("campusshare");
            try {
                FileHandler fh = new FileHandler("campusshare.log", true);
                fh.setFormatter(new SimpleFormatter());
                logger.addHandler(fh);
            } catch (IOException e) {
                logger.warning("Log file unavailable: " + e.getMessage());
            }
        }
        return logger;
    }
}

// ---------- Resource: interface + overloading + thread-safe borrow ----------
class Resource implements Borrowable {
    private String name;
    private boolean available;
    private String borrower;

    Resource(String name) { this(name, true, "-"); }
    Resource(String name, boolean available, String borrower) {
        this.name = name; this.available = available; this.borrower = borrower;
    }

    public String getName() { return name; }
    public boolean isAvailable() { return available; }
    public String getBorrower() { return borrower; }

    // synchronized => two threads can never borrow the same item together
    public synchronized void borrow(String by) throws ResourceNotAvailableException {
        if (!available)
            throw new ResourceNotAvailableException(name + " is already borrowed by " + borrower);
        available = false;
        borrower = by;
    }

    public synchronized void giveBack() { available = true; borrower = "-"; }

    // METHOD OVERLOADING (compile-time polymorphism)
    String display() { return name; }
    String display(int id) {
        return String.format("%d. %-26s %s", id, name,
                available ? "Available" : "Borrowed by " + borrower);   // STRING HANDLING
    }
    @Override public String toString() { return display(); }
}

// ---------- FILE I/O ----------
class FileStore {
    static final String FILE = "campusshare_data.txt";

    static void save(ArrayList<Resource> list) {
        try (PrintWriter pw = new PrintWriter(new FileWriter(FILE))) {
            for (Resource r : list)
                pw.println(r.getName() + "|" + r.isAvailable() + "|" + r.getBorrower());
        } catch (IOException e) {
            AppLog.get().severe("Save failed: " + e.getMessage());
        }
    }

    static ArrayList<Resource> load() {
        ArrayList<Resource> list = new ArrayList<>();
        File f = new File(FILE);
        if (!f.exists()) {
            String[] defaults = {"Java Programming Book", "Data Structures Notes", "Laptop",
                    "Scientific Calculator", "Arduino Kit", "Lab Coat", "Drawing Board"};
            for (String n : defaults) list.add(new Resource(n));         // LOOPING
            return list;
        }
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) {                     // LOOPING
                String[] p = line.split("\\|");                          // STRING HANDLING
                if (p.length == 3) list.add(new Resource(p[0], Boolean.parseBoolean(p[1]), p[2]));
            }
        } catch (IOException e) {
            AppLog.get().severe("Load failed: " + e.getMessage());
        }
        return list;
    }
}

// ---------- THREADING ----------
class ClockThread extends Thread {
    private final Label label;
    ClockThread(Label label) { this.label = label; setDaemon(true); }
    @Override public void run() {
        while (!isInterrupted()) {
            label.setText("Time: " + java.time.LocalTime.now().withNano(0));
            try { Thread.sleep(1000); } catch (InterruptedException e) { return; }
        }
    }
}

// ---------- MAIN GUI (AWT + EVENT HANDLING) ----------
public class CampusShare extends Frame implements ActionListener {
    private final ArrayList<Resource> resources = FileStore.load();
    private final ArrayList<Resource> shown = new ArrayList<>();
    private final HashMap<String, ArrayList<String>> history = new HashMap<>();   // COLLECTIONS
    private final java.awt.List list = new java.awt.List(10);
    private final TextField nameField = new TextField(14), searchField = new TextField(14);
    private final TextArea console = new TextArea(6, 50);
    private final Button borrowBtn = new Button("Borrow"), returnBtn = new Button("Return");
    private final Label clock = new Label("Time: --:--:--");
    private final Logger log = AppLog.get();

    CampusShare() {
        super("CampusShare - Student Resource Sharing");
        setLayout(new BorderLayout(8, 8));
        setBackground(new Color(238, 235, 255));

        Panel top = new Panel(new FlowLayout(FlowLayout.LEFT));
        top.add(new Label("Student name:")); top.add(nameField);
        top.add(new Label("Search:")); top.add(searchField); top.add(clock);

        Panel mid = new Panel();
        mid.add(borrowBtn); mid.add(returnBtn);
        borrowBtn.setBackground(new Color(108, 76, 245)); borrowBtn.setForeground(Color.WHITE);
        returnBtn.setBackground(new Color(255, 107, 87)); returnBtn.setForeground(Color.WHITE);
        console.setEditable(false);

        Panel south = new Panel(new BorderLayout());
        south.add(mid, BorderLayout.NORTH); south.add(console, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH); add(list, BorderLayout.CENTER); add(south, BorderLayout.SOUTH);

        // EVENT HANDLING: action, key and window events
        borrowBtn.addActionListener(this);
        returnBtn.addActionListener(this);
        searchField.addKeyListener(new KeyAdapter() {
            @Override public void keyReleased(KeyEvent e) { refresh(); }
        });
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                FileStore.save(resources);
                log.info("CampusShare closed");
                dispose();
                System.exit(0);
            }
        });

        new ClockThread(clock).start();
        refresh();
        log.info("CampusShare started");
        setSize(620, 460);
    }

    private void refresh() {
        String key = searchField.getText().trim().toLowerCase();
        shown.clear();
        list.removeAll();
        for (Resource r : resources) {
            if (r.getName().toLowerCase().contains(key)) {
                shown.add(r);
                list.add(r.display(shown.size()));
            }
        }
    }

    private void say(String msg) { console.append(msg + "\n"); }

    @Override public void actionPerformed(ActionEvent e) {
        String name = nameField.getText().trim();
        int idx = list.getSelectedIndex();
        if (name.isEmpty()) { say("Please enter your name first."); return; }
        if (idx < 0) { say("Please select a resource."); return; }

        User user = new Student(name);                     // POLYMORPHISM (parent reference)
        Resource r = shown.get(idx);
        try {
            if (e.getSource() == borrowBtn) {
                r.borrow(user.getName());
                history.computeIfAbsent(name, k -> new ArrayList<>()).add(r.getName());
                say(user.displayRole() + " " + name + " borrowed " + r.getName());
                log.info(name + " borrowed " + r.getName());
            } else if (r.getBorrower().equalsIgnoreCase(name)) {
                r.giveBack();
                say(name + " returned " + r.getName());
                log.info(name + " returned " + r.getName());
            } else {
                say("Only " + r.getBorrower() + " can return this item.");
            }
        } catch (ResourceNotAvailableException ex) {       // EXCEPTION HANDLING
            say("Error: " + ex.getMessage());
            log.warning(ex.getMessage());
        } finally {
            FileStore.save(resources);
            refresh();
        }
        StringBuilder sb = new StringBuilder(name + " has borrowed: ");   // STRING HANDLING
        for (String item : history.getOrDefault(name, new ArrayList<>())) sb.append(item).append("; ");
        say(sb.toString());
    }

    public static void main(String[] args) {
        EventQueue.invokeLater(() -> new CampusShare().setVisible(true));
    }
}
