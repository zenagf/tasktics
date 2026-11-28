# Week 5: Encapsulation

Sumber: `Week5 - Encapsulation.pdf` (9 halaman) — Afrizal Doewes.
Video terkait di SPADA: https://www.youtube.com/watch?v=Lo8Y1oU6JGU

## 1. Definisi Encapsulation (Slide 2)
- Mengikat data (atribut) dan method yang beroperasi pada data tersebut ke dalam satu unit (`class`).
- Variabel class disembunyikan dari class lain dan hanya dapat diakses melalui method class tersebut (*data hiding*).

## 2. Access Modifiers (Slide 3–6)
Referensi slide: https://www.geeksforgeeks.org/access-modifiers-java/

| Modifier | Class | Package | Subclass (beda package) | World |
| --- | :---: | :---: | :---: | :---: |
| `public` | Y | Y | Y | Y |
| `protected` | Y | Y | Y | N |
| *no modifier* (default/package-private) | Y | Y | N | N |
| `private` | Y | N | N | N |

Ilustrasi visibilitas pada slide 5 (`Package One: Alpha, Beta`; `Package Two: AlphaSub extends Alpha, Gamma`):
- `public`: diakses dari semua (`Alpha, Beta, AlphaSub, Gamma`).
- `protected`: diakses oleh `Alpha, Beta, AlphaSub` (tidak oleh `Gamma`).
- *no modifier*: diakses oleh `Alpha, Beta` (tidak oleh `AlphaSub, Gamma`).
- `private`: hanya diakses oleh `Alpha`.

## 3. Getter & Setter (Slide 7–9)
Untuk menerapkan enkapsulasi:
1. Deklarasikan atribut class sebagai `private`.
2. Sediakan method `public` **getter** (mengambil nilai) dan **setter** (mengubah nilai).

```java
public class Person {
    private String name; // private = restricted access

    // Getter
    public String getName() {
        return name;
    }

    // Setter
    public void setName(String newName) {
        this.name = newName;
    }
}
```
