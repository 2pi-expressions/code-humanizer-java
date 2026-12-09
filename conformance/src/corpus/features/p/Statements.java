package p;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

class Statements<T extends Comparable<T>> {
    int counter;

    int control(int a, int b) {
        if (a > b) return a;
        else if (a < b) return b;
        else counter++;
        if (a > 0) if (b > 0) counter += 2; else counter -= 2;
        for (int i = 0; i < a; i++) counter++;
        for (int value : new int[] {a, b}) counter += value;
        while (counter > 100) counter /= 2;
        do counter--; while (counter > 50);
        outer:
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                if (i * j > 2) break outer;
                if (j == i) continue outer;
            }
        }
        return counter;
    }

    List<String> lambdas(List<T> items) throws IOException {
        var result = new ArrayList<String>();
        Function<T, String> name = item -> String.valueOf(item);
        items.forEach(item -> result.add(name.apply(item)));
        items.stream().map(Object::toString).forEach(result::add);
        try (var reader = new StringReader("x")) {
            result.add(String.valueOf((char) reader.read()));
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new IOException(e);
        } finally {
            counter = 0;
        }
        Runnable task = new Runnable() {
            @Override
            public void run() {
                counter++;
            }
        };
        task.run();
        record Pair(String left, String right) {
        }
        enum Color { RED, GREEN }
        result.add(new Pair("a", "b").left() + Color.RED);
        return result;
    }

    int switches(String day) {
        int length = switch (day) {
            case "MONDAY", "FRIDAY" -> 6;
            case "TUESDAY" -> 7;
            default -> {
                int k = day.length();
                yield k;
            }
        };
        switch (length) {
            case 6:
                counter++;
                break;
            default:
                counter--;
        }
        return length;
    }
}
