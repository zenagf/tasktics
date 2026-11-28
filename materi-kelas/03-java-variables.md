# Week 3: Java Variables & Data Types

Sumber: `Week3 - Java Variables.pdf` (13 halaman) — Afrizal Doewes.

## 1. Deklarasi Variabel (Slide 2–3)
Variabel adalah lokasi penyimpanan bernama di memori. Di Java, variabel harus dideklarasikan dengan tipe datanya sebelum digunakan:
```java
dataType variableName = value;

int number = 10;
int x = 5, y = 8, z = 10;
x = y = z = 10;
```

## 2. Tipe Data Primitif & Non-Primitif (Slide 4–7)
Referensi slide: https://www.w3schools.com/java/java_data_types.asp

### Tipe Data Primitif (Slide 5)
| Data Type | Size | Description |
| --- | --- | --- |
| `byte` | 1 byte | Bilangan bulat dari `-128` sampai `127` |
| `short` | 2 bytes | Bilangan bulat dari `-32,768` sampai `32,767` |
| `int` | 4 bytes | Bilangan bulat dari `-2,147,483,648` sampai `2,147,483,647` |
| `long` | 8 bytes | Bilangan bulat dari `-9,223,372,036,854,775,808` sampai `9,223,372,036,854,775,807` |
| `float` | 4 bytes | Bilangan desimal (~6–7 digit desimal) |
| `double` | 8 bytes | Bilangan desimal (~15 digit desimal) |
| `boolean` | 1 bit | Nilai `true` atau `false` |
| `char` | 2 bytes | Satu karakter / nilai ASCII |

### Tipe Data Non-Primitif (Reference Types) & Autoboxing/Unboxing (Slide 6–7)
- Tipe referensi adalah objek instansi dari class (contoh: `Integer`, `String`, `Array`) yang memiliki method khusus seperti `equals()`, `compareTo()`, dll.
- **Autoboxing:** konversi otomatis primitif ke *wrapper class*: `Integer boxed = 5;`
- **Unboxing:** konversi otomatis *wrapper class* ke primitif: `int unboxed = boxed;`

## 3. Penamaan Variabel / Identifiers (Slide 8–9)
- Gunakan nama deskriptif (misal `totalVolume` alih-alih `x`).
- Aturan: boleh mengandung huruf, angka, `_`, dan `$`; mulai dengan huruf kecil (tanpa spasi); *case-sensitive*; tidak boleh memakai *reserved keywords* Java (`int`, `boolean`, dll.).

## 4. Scope Variabel di Java (Slide 10–13)
1. **Local Variable:** dideklarasikan di dalam method/constructor/block; hanya hidup selama blok dieksekusi; **tidak punya nilai default** (harus diinisialisasi sebelum dipakai).
2. **Instance Variable:** dideklarasikan di dalam class di luar method; milik masing-masing objek; **memiliki nilai default** (`0` untuk angka, `false` untuk boolean, `null` untuk referensi objek).
3. **Static (Class) Variable:** milik class (hanya ada 1 salinan per class berapa pun objeknya); tidak boleh berupa variabel lokal.
