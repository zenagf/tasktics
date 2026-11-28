# Week 7: Abstraction

Sumber: `Week7 - Abstraction.pdf` (8 halaman) — Afrizal Doewes.

## 1. Konsep Abstraction (Slide 2–3)
- Menyembunyikan detail implementasi yang kompleks dan hanya menampilkan fitur esensial dari suatu objek (*what it does* alih-alih *how it does it*).
- Di Java dicapai melalui: **Abstract Classes** dan **Interfaces**.

## 2. Abstract Class (Slide 4–5)
- Tidak dapat diinstansiasi langsung dengan `new`; harus diturunkan (*extends*) oleh subclass.
- Dapat memiliki `abstract` method (tanpa body) maupun method konkret (dengan body), serta field dan constructor.
- Cocok ketika beberapa class berbagi karakteristik umum.

```java
abstract class Animal {
    abstract void sound(); // Abstract method

    void eat() { // Concrete method
        System.out.println("Eating...");
    }
}
```

## 3. Interface (Slide 6–7)
- Kontrak yang sepenuhnya abstrak; tidak dapat diinstansiasi langsung.
- Class pengimplementasi (`implements`) wajib meng-override seluruh method interface.
- Method di interface secara default bersifat `public abstract` (Java 8+ juga mengizinkan `default` methods); atribut secara default `public static final`.
- Cocok untuk mendefinisikan kapabilitas dan mendukung *multiple inheritance* di Java.

```java
interface Drawable {
    void draw(); // Abstract method
}

class Circle implements Drawable {
    public void draw() {
        System.out.println("Drawing a Circle");
    }
}
```

## 4. Kapan Menggunakan Abstraction? (Slide 8)
- Saat ada beberapa implementasi berbeda untuk satu konsep yang sama.
- Saat ingin menyediakan template bagi class lain atau memisahkan *interface* dari *implementation*.
