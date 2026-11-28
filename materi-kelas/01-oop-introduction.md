# Week 1: Introduction to Object-Oriented Programming

Sumber: `Week 1 - OOP Introduction.pdf` (13 halaman) — Afrizal Doewes.

## 1. Apa itu OOP? (Slide 2–5)
- **Object-Oriented Programming (OOP):** paradigma pemrograman berbasis konsep *object* yang memuat data (*attributes*) dan perilaku (*methods*).
- **Empat prinsip utama OOP:**
  - **Encapsulation:** membungkus data dan method yang beroperasi pada data tersebut.
  - **Inheritance:** membuat class baru berdasarkan class yang sudah ada.
  - **Polymorphism:** menggunakan satu antarmuka untuk merepresentasikan berbagai tipe berbeda.
  - **Abstraction:** menyembunyikan detail implementasi kompleks dan hanya menampilkan bagian penting.
- **Prosedural vs OOP:** prosedural berfokus pada fungsi/prosedur (data dan fungsi terpisah), sedangkan OOP berfokus pada objek dan interaksinya (data dan method digabung dalam objek).
- **Manfaat OOP:** *Reusability*, *Modularity*, *Scalability*, dan kemudahan *Maintenance*.

## 2. Pengenalan Java & Setup (Slide 6–9)
- Bahasa populer yang *platform-independent* dengan prinsip **Write Once, Run Anywhere (WORA)** berkat **Java Virtual Machine (JVM)**.
- Sejarah singkat: 1991 dibuat tim James Gosling (Sun Microsystems), 1995 rilis Java 1.0, 2010 diakuisisi Oracle ($7.4 miliar).
- Setup environment: instal **JDK** dan IDE (IntelliJ IDEA, Eclipse, atau NetBeans), lalu verifikasi dengan program *Hello World*.

## 3. Proses Kompilasi & Eksekusi Java (Slide 10–12)
1. **Source Code (`.java`)**: kode sumber tingkat tinggi yang ditulis programmer.
2. **Compilation (`javac`)**: menghasilkan file **bytecode (`.class`)** yang netral platform.
3. **JVM**: menjalankan bytecode pada masing-masing OS (Windows, macOS, Linux).
4. **Class Loader**: memuat `.class` ke memori, menjaga keamanan dan namespace.
5. **Bytecode Verification**: memverifikasi keamanan dan kebenaran bytecode sebelum eksekusi.
6. **Just-In-Time (JIT) Compilation**: mengonversi bytecode yang sering dieksekusi menjadi *native machine code* saat runtime.
7. **Execution**: prosesor mengeksekusi *machine code* sementara JVM mengelola memori dan *garbage collection*.

Ringkasan alur:
`Source Code (.java) -> Bytecode (.class) -> JVM -> JIT Compilation -> Machine Code Execution`
