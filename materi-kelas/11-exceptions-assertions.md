# Week 11: Exceptions and Assertions

Sumber: `Week11 - Exceptions & Assertions - Revised.pdf` (19 halaman) — Afrizal Doewes.

## 1. Konsep & Hierarki Exception (Slide 2–4)
- **Exception:** kejadian saat runtime yang mengganggu alur normal program (misal pembagian dengan nol, indeks array invalid, gagal baca file). *Syntax error* menghentikan kompilasi; *exception* dilempar saat eksekusi.
- **Hierarki (`Throwable`):**
  - **`Error` (unchecked):** masalah serius JVM/sistem (`OutOfMemoryError`, `StackOverflowError`) yang biasanya tidak ditangani kode aplikasi.
  - **`Exception`:**
    - **Checked Exceptions:** wajib ditangani (`try-catch`) atau dideklarasikan (`throws`), misal `IOException`, `SQLException`.
    - **Unchecked Exceptions (`RuntimeException`):** tidak wajib ditangkap/dideklarasikan, misal `ArithmeticException`, `NullPointerException`.

## 2. `try-catch`, Multiple Catch, `finally`, dan `try-with-resources` (Slide 5–11)
- **`try-catch`:** menempatkan blok `catch` yang lebih spesifik sebelum yang lebih umum; hanya blok `catch` pertama yang cocok yang dijalankan.
- **`finally`:** hampir selalu dijalankan setelah `try/catch` (baik terjadi exception maupun tidak), cocok untuk *cleanup*.
- **`try-with-resources` (Java 7+):** otomatis menutup resource yang mengimplementasikan `AutoCloseable`:
```java
try (FileReader file = new FileReader("data.txt")) {
    int firstChar = file.read();
    System.out.println(firstChar);
} catch (IOException e) {
    System.out.println("File error: " + e.getMessage());
}
```

## 3. `throw`, `throws`, dan Custom Exceptions (Slide 12–13)
- `throw`: melempar objek exception di dalam method (`throw new IllegalArgumentException("Invalid age");`).
- `throws`: mendeklarasikan pada signature method bahwa method dapat melempar exception (`void readFile() throws IOException`).
- **Custom Exception:** turunkan dari `Exception` (checked) atau `RuntimeException` (unchecked):
```java
class MyCustomException extends Exception {
    MyCustomException(String message) {
        super(message);
    }
}
```

## 4. Assertions (Slide 14–17)
- Memeriksa asumsi internal programmer; melempar `AssertionError` bila kondisi `false` saat diaktifkan:
  ```java
  assert condition : "Error message";
  ```
- **Default-nya nonaktif** saat runtime: aktifkan dengan `java -ea MyProgram`, matikan dengan `java -da MyProgram`.
- **Aturan:** *expected invalid input* (dari user) → validasi / exception; *impossible internal state* → `assert`. Jangan pernah pakai `assert` untuk validasi input wajib.
