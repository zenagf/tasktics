# Week 13: Java GUI

Sumber: `Week13 - Java GUI.pdf` (22 halaman) — Afrizal Doewes.
Tautan tambahan di SPADA:
- Download JavaFX: https://gluonhq.com/products/javafx/#downloads
- Setting JavaFX di VSCode: https://openjfx.io/openjfx-docs//ide-vscode.html
- JavaFX Tutorial: https://www.tutorialspoint.com/javafx/index.htm

## 1. Konsep GUI & Framework di Java (Slide 2–5)
- Aplikasi console berjalan sekuensial, sedangkan **GUI** bersifat **event-driven** (aksi user → Event → Listener → pembaruan UI pada *Event Dispatch Thread / EDT*).
- **Tiga toolkit GUI Java:**
  - **AWT:** toolkit awal berbasis komponen native (*heavyweight*).
  - **Swing (`javax.swing.*`):** toolkit desktop matang (`JFrame`, `JPanel`, `JLabel`, `JButton`, `JTextField`, `JOptionPane`, `JTable`).
  - **JavaFX:** toolkit modern dengan dukungan CSS, FXML, dan multimedia (di JDK modern dipasang sebagai library terpisah).

## 2. Layout Managers (Slide 10–14)
- **Null layout (`setLayout(null)`):** posisi manual dengan `setBounds(x, y, w, h)`.
- **`FlowLayout`:** menyusun komponen mendatar lalu pindah baris bila penuh.
- **`BorderLayout`:** membagi container menjadi 5 wilayah (`NORTH`, `SOUTH`, `EAST`, `WEST`, `CENTER`).
- **`GridLayout(rows, cols)`:** kisi sel berukuran sama besar.
- Desain kompleks dibangun dengan menyarangkan (`nesting`) beberapa `JPanel` dengan layout berbeda.

## 3. Menampilkan Gambar & Event Handling (Slide 15–21)
- Gambar: `new ImageIcon("path.jpg")` dimasukkan ke `new JLabel(imageIcon)`.
- Event handling: pasang `ActionListener` (atau ekspresi lambda `e -> { ... }`) pada `JButton`, dan mulai GUI di EDT lewat `SwingUtilities.invokeLater(...)`:

```java
import javax.swing.*;
import java.awt.*;

public class GreetingApp extends JFrame {
    private final JTextField input = new JTextField(15);
    private final JLabel output = new JLabel("Enter a name");

    public GreetingApp() {
        super("Greeting App");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JPanel panel = new JPanel(new GridLayout(3, 1, 8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        JButton greet = new JButton("Greet");
        panel.add(input);
        panel.add(greet);
        panel.add(output);

        greet.addActionListener(e -> {
            String name = input.getText().trim();
            output.setText(name.isEmpty() ? "Please enter a name" : "Hello, " + name + "!");
        });

        add(panel);
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(GreetingApp::new);
    }
}
```

**Penerapan OOP pada GUI (Slide 21):**
- *Inheritance:* `class GreetingApp extends JFrame`
- *Encapsulation:* field UI bersifat `private`
- *Objects:* komponen dibuat dengan `new`
- *Interfaces & Polymorphism:* `ActionListener` lewat `addActionListener(...)`

## 4. Latihan (Slide 22)
Buat *Student Registration Form* di Swing dengan field `Name`, `Student ID`, `GPA`, tombol `Submit`, validasi (`Name`/`Student ID` tidak kosong, `GPA` antara `0`–`4`), dan tampilkan hasil/error lewat `JOptionPane` atau `JLabel`.
