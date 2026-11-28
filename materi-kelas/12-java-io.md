# Week 12: Java I/O

Sumber: `Week12 - Java IO.pdf` (16 halaman) — Afrizal Doewes.

## 1. Konsep Streams (`java.io`) (Slide 2–4)
- **Stream:** abstraksi sumber/tujuan data I/O (file, jaringan, konsol).
- **Byte Streams:** untuk data biner mentah (gambar, audio, video) → `FileInputStream`, `FileOutputStream`, `BufferedInputStream`, `BufferedOutputStream`.
- **Character Streams:** untuk data teks dengan encoding karakter (misal UTF-8) → `FileReader`, `FileWriter`, `BufferedReader`, `BufferedWriter`.

## 2. Character Streams: `FileReader/Writer` & `BufferedReader/Writer` (Slide 5–8)
- `FileReader` / `FileWriter` membaca/menulis per karakter.
- `BufferedReader` (`readLine()`) & `BufferedWriter` (`newLine()`) lebih efisien untuk membaca/menulis teks per baris:
```java
BufferedReader br = new BufferedReader(new FileReader("input.txt"));
String line;
while ((line = br.readLine()) != null) {
    System.out.println(line);
}
br.close();
```

## 3. Byte Streams: `FileInputStream` & `FileOutputStream` (Slide 9–10)
- Untuk file berukuran besar, gunakan buffer (misal `byte[] buffer = new byte[8192];`):
```java
byte[] buffer = new byte[8192];
int bytesRead;
while ((bytesRead = fis.read(buffer)) != -1) {
    fos.write(buffer, 0, bytesRead);
}
```

## 4. Class `File` & Penanganan Exception I/O (Slide 11–13)
- Method penting `File`: `exists()`, `createNewFile()`, `delete()`, `length()`.
- Operasi I/O dapat melempar `FileNotFoundException` atau `IOException`, sehingga wajib dibungkus `try-catch` (atau `throws`).

## 5. Serialization & `RandomAccessFile` (Slide 14–16)
- **Serialization:** mengubah objek menjadi *byte stream* (`ObjectOutputStream.writeObject`) dan memulihkannya kembali (`ObjectInputStream.readObject`).
- **`RandomAccessFile`:** membaca/menulis pada posisi byte tertentu secara acak dengan `seek(long pos)`, misal mode `"rw"`.
