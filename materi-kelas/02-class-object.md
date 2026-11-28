# Week 2: Class & Object

Sumber: `Week 2 - Class & Object.pdf` (8 halaman) — Afrizal Doewes.
Video terkait di SPADA: https://www.youtube.com/watch?v=GLNZJI0oiY8

## 1. Ringkasan & Sejarah OOP (Slide 2–3)
- Objek merepresentasikan entitas dunia nyata dengan atribut (data) dan perilaku (method).
- Sejarah: dikonseptualisasikan 1960-an; **Simula (1967)** memperkenalkan class & object; **Smalltalk (1970-an, Alan Kay)** mempopulerkan prinsip OOP; **Java (1995)** mengadopsi OOP sebagai fitur inti.

## 2. Class & Object (Slide 4–6)
- **Class:** cetak biru (*blueprint* / template) untuk membuat objek; mendefinisikan atribut dan method.
  ```java
  class Cat {
      void speak() {
          System.out.println("Hello");
      }
  }
  ```
- **Object:** instansiasi (*instance*) dari class menggunakan keyword `new`:
  ```java
  ClassName obj = new ClassName();
  ```
- Mengakses atribut dan method memakai notasi titik (`.`): `obj.method()`.

## 3. Constructor (Slide 7)
- Method khusus yang dipanggil otomatis saat objek dibuat (`new`), umumnya untuk menginisialisasi atribut objek.
- Namanya sama persis dengan nama class dan **tidak memiliki return type**.

## 4. Alokasi Memori di Java (Slide 8)
- **Heap Memory:** tempat objek dialokasikan secara dinamis setiap kali `new` dipanggil.
- **Stack Memory:** menyimpan variabel lokal dan referensi objek (tiap pemanggilan method membuat *stack frame* baru).
- **Garbage Collection:** JVM menghapus objek di heap secara otomatis ketika objek tidak lagi memiliki referensi.
