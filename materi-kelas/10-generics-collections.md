# Week 10: Java Generics & Collections

Sumber: `Week10 - Generics & Collections.pptx` (19 slide) — Afrizal Doewes.

## 1. Generics & Diamond Operator (Slide 2–4, 9)
- Diperkenalkan di JDK 5.0 untuk **type safety** (mendeteksi kesalahan tipe saat *compile time*) dan *code reusability*.
- **Diamond Operator (`<>`, Java 7+):** compiler menyimpulkan parameter tipe di sisi kanan secara otomatis:
```java
List<String> list = new ArrayList<>();
Map<Integer, String> map = new HashMap<>();
```

## 2. Java Collections Framework (Slide 5–15)
Arsitektur terpadu untuk menyimpan dan memanipulasi kumpulan objek (`List`, `Set`, `Queue`, `Map`).

### `List` (Slide 7–8)
- Terurut berdasarkan indeks, **mengizinkan duplikat**.
- Implementasi: `ArrayList` (cepat untuk *random access*), `LinkedList` (lebih baik untuk sering *insert/remove*).
```java
List<String> names = new ArrayList<>();
names.add("Alice");
names.add("Bob");
names.add("Alice"); // [Alice, Bob, Alice]
```

### `Set` (Slide 10–11)
- **Tidak mengizinkan duplikat**.
- Implementasi: `HashSet` (tidak terurut, akses cepat), `TreeSet` (terurut).
```java
Set<String> uniqueNames = new HashSet<>();
uniqueNames.add("Alice");
uniqueNames.add("Bob");
uniqueNames.add("Alice"); // diabaikan
```

### `Queue` (Slide 12–13)
- Mengikuti urutan **FIFO** (*First-In-First-Out*); contoh: penjadwalan tugas.
- Implementasi: `LinkedList`, `PriorityQueue` (berdasarkan prioritas).
```java
Queue<Integer> queue = new LinkedList<>();
queue.add(1); queue.add(2); queue.add(3);
System.out.println(queue.poll()); // 1
```

### `Map` (Slide 14–15)
- Pasangan *key-value*, dengan **key unik**.
- Implementasi: `HashMap` (tidak terurut, izinkan key/value `null`), `TreeMap` (terurut berdasarkan key).
```java
Map<String, Integer> scores = new HashMap<>();
scores.put("Alice", 85);
scores.put("Bob", 90);
for (Map.Entry<String, Integer> e : scores.entrySet()) {
    System.out.println("Key : " + e.getKey() + ", Value : " + e.getValue());
}
```

## 3. Utility Methods di Class `Collections` (`java.util.Collections`) (Slide 16–19)
Method statis untuk manipulasi koleksi:
- `Collections.sort(list)` — mengurutkan `List` menaik.
- `Collections.max(coll)` — nilai maksimum.
- `Collections.min(coll)` — nilai minimum.
- `Collections.shuffle(list)` — mengacak urutan elemen `List`.
