# Week 9: String Operations in Java

Sumber: `Week9 - String.pdf` (20 halaman) — Afrizal Doewes.

## 1. String & Immutability (Slide 2–4)
- `String` (dari paket `java.lang`) adalah urutan karakter yang bersifat **immutable** (nilainya tidak dapat diubah setelah dibuat; setiap modifikasi menghasilkan objek `String` baru).
- Manfaat *immutability*: mendukung optimasi *String Pool* dan *thread safety*.

### Method Umum `String` (Slide 3)
| Method | Deskripsi |
| --- | --- |
| `length()` | Mengembalikan panjang string |
| `charAt(int index)` | Mengembalikan karakter pada indeks tertentu |
| `substring(int beginIndex)` | Mengembalikan substring mulai dari indeks tertentu |
| `substring(int beginIndex, int endIndex)` | Mengembalikan substring di antara dua indeks |
| `indexOf(String str)` | Mengembalikan indeks kemunculan pertama substring |
| `toLowerCase()` | Mengubah ke huruf kecil |
| `toUpperCase()` | Mengubah ke huruf besar |
| `trim()` | Menghapus spasi di awal dan akhir |
| `replace(char oldChar, char newChar)` | Mengganti seluruh kemunculan karakter |
| `equals(String anotherString)` | Membandingkan kesamaan isi dua string |
| `equalsIgnoreCase(String anotherString)` | Membandingkan dua string tanpa membedakan huruf besar/kecil |

## 2. String Pool & Memori (Slide 5–7)
Referensi slide: https://www.javatpoint.com/string-pool-in-java
- **String literal** disimpan di *String Pool*; literal identik merujuk ke referensi yang sama (`"Java" == "Java"` adalah `true`).
- **`new String("Java")`** selalu membuat objek baru di **Heap**, sehingga `new String("Java") == "Java"` bernilai `false`.

## 3. Concatenation & Comparison (Slide 8–11)
- Penggabungan: operator `+` atau method `.concat(...)`.
- Perbandingan: selalu gunakan `.equals()` atau `.equalsIgnoreCase()` untuk membandingkan **isi** string; operator `==` hanya membandingkan **referensi objek**.

## 4. `StringBuilder` dan `StringBuffer` (Slide 12–19)
Referensi slide: https://www.geeksforgeeks.org/stringbuffer-vs-stringbuilder/
- Alternatif **mutable** agar penggabungan/modifikasi berulang (misal di dalam loop) tidak membuat banyak objek baru di memori.
- **`StringBuilder`:** tidak *synchronized* → **lebih cepat**, cocok untuk *single-threaded*.
- **`StringBuffer`:** semua method *synchronized* → *thread-safe*, lebih lambat, cocok untuk *multi-threaded*.
- Method utama keduanya: `append()`, `insert()`, `delete()`, `reverse()`.

```java
StringBuilder sb = new StringBuilder("Hello");
sb.append(" World");
sb.insert(6, "Java ");
sb.reverse();
System.out.println(sb); // Output: dlroW avaJ olleH
```

## 5. Latihan (Slide 20)
1. Membalik string (*reverse*).
2. Menghitung jumlah huruf vokal pada string.
3. Mengecek apakah dua string merupakan *anagram*.
4. Mengubah string ke huruf kapital tanpa memakai `toUpperCase()`.
