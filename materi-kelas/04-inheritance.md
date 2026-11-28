# Week 4: Inheritance

Sumber: `Week4 - Inheritance.pdf` (12 halaman) — Afrizal Doewes.

## 1. Konsep & Sintaks Dasar (Slide 2–5)
- **Inheritance** memungkinkan class baru (*derived/child/subclass*) mewarisi properti dan perilaku (*method*) dari class yang sudah ada (*base/parent/superclass*).
- Tujuan: *Reusability*, *Extensibility*, dan membangun hubungan hierarkis.
- Menggunakan keyword `extends`:
```java
class Animal {
    void eat() {
        System.out.println("Animal eats food.");
    }
}

class Cat extends Animal {
    void miauw() {
        System.out.println("Miauw.");
    }
}
```

## 2. Method Overriding (Slide 6–7)
- Subclass menyediakan implementasi spesifik untuk method yang sudah ada di superclass.
- **Aturan:** nama, return type, dan parameter harus sama dengan superclass; tidak boleh meng-override method `final`, `static`, atau `private`.
```java
class Animal {
    void sound() {
        System.out.println("Animal makes a sound");
    }
}

class Cat extends Animal {
    @Override
    void sound() {
        System.out.println("Cat meows");
    }
}
```

## 3. Keyword `super` & Constructor (Slide 8–10)
- `super` merujuk ke objek parent class terdekat:
  - Memanggil method parent: `super.methodName()`
  - Memanggil constructor parent: `super(...)`
```java
class Animal {
    void eat() {
        System.out.println("Animal eats");
    }
}

class Cat extends Animal {
    void eat() {
        super.eat(); // Calls Animal's eat method
        System.out.println("Cat eats fish");
    }
}
```
- **Perilaku Constructor:** constructor superclass selalu dipanggil terlebih dahulu sebelum constructor subclass; jika superclass tidak memiliki *no-arg constructor*, subclass wajib memanggil `super(...)` secara eksplisit.

## 4. Jenis Inheritance di Java (Slide 11–12)
1. **Single Inheritance:** `class B extends A` (satu subclass mewarisi satu superclass).
2. **Multilevel Inheritance:** `A -> B -> C` (`B extends A`, `C extends B`).
3. **Hierarchical Inheritance:** beberapa subclass mewarisi satu superclass (`B extends A`, `C extends A`).
4. **Multiple Inheritance:** **tidak didukung langsung** pada class di Java (`class C extends A, B` tidak valid), tetapi dicapai melalui **interfaces**.
