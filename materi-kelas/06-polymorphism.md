# Week 6: Polymorphism

Sumber: `Week6 - Polymorphism.pdf` (9 halaman) — Afrizal Doewes.
Video terkait di SPADA: https://www.youtube.com/watch?v=FRS0QCUbRGY

## 1. Konsep Polymorphism (Slide 2–4)
- **Polymorphism** (*"many forms"*) memungkinkan objek diperlakukan sebagai instansi dari parent class-nya ketika beberapa class terhubung lewat inheritance.
- Dicapai melalui dua cara:
  1. **Run-time Polymorphism (*Dynamic Binding*)**
  2. **Compile-time Polymorphism (*Static Binding*)**

## 2. Run-time Polymorphism — Method Overriding & Upcasting (Slide 5–7)
- Dicapai lewat **method overriding** (*Dynamic Method Dispatch*): pemanggilan method ditentukan saat runtime.
- **Upcasting:** objek subclass direferensikan oleh tipe superclass (`Animal myDog = new Dog();`).

```java
class Animal {
    void sound() {
        System.out.println("Animal makes a sound");
    }
}

class Dog extends Animal {
    void sound() {
        System.out.println("Dog barks");
    }
}

class Cat extends Animal {
    void sound() {
        System.out.println("Cat meows");
    }
}

public class TestPolymorphism {
    public static void main(String[] args) {
        Animal myDog = new Dog();
        Animal myCat = new Cat();
        myDog.sound(); // Output: Dog barks
        myCat.sound(); // Output: Cat meows
    }
}
```

## 3. Compile-time Polymorphism — Method Overloading (Slide 8–9)
- Dicapai lewat **method overloading**: beberapa method dengan **nama sama** namun **daftar parameter berbeda** (tipe data atau jumlah parameter); diputuskan saat *compile time*.
- (*Operator overloading* tidak didukung di Java, berbeda dengan C++.)

```java
class MathOperations {
    int add(int a, int b) {
        return a + b;
    }

    double add(double a, double b) {
        return a + b;
    }

    int add(int a, int b, int c) {
        return a + b + c;
    }
}
```
