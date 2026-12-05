package tasktics;

import java.util.ArrayList;
import java.util.Random;

final class MathQuiz {
    static final int TOTAL = 5;
    static final int REQUIRED = 3;
    record Question(String prompt, int answer) {}

    private final ArrayList<Question> questions = new ArrayList<>();
    private int correct;
    private int answered;

    MathQuiz(Random random) {
        while (questions.size() < TOTAL) {
            int a = random.nextInt(2, 13);
            int b = random.nextInt(2, 10);
            Question question = switch (random.nextInt(3)) {
                case 0 -> new Question(a + " + " + b, a + b);
                case 1 -> new Question(Math.max(a, b) + " − " + Math.min(a, b), Math.abs(a - b));
                default -> new Question(a + " × " + b, a * b);
            };
            if (!questions.contains(question)) {
                questions.add(question);
            }
        }
    }

    Question current() { return questions.get(answered); }
    int number() { return answered + 1; }
    int correct() { return correct; }
    boolean finished() { return answered == TOTAL; }
    boolean passed() { return finished() && correct >= REQUIRED; }

    boolean answer(int answer) {
        boolean right = current().answer() == answer;
        if (right) {
            correct++;
        }
        answered++;
        return right;
    }
}
