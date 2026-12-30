package ohiro.nest.onarea.command;

import java.util.List;

final class Completions {

    private Completions() {}

    static void partial(String token, Iterable<String> candidates, List<String> out) {
        for (String candidate : candidates) {
            if (candidate.regionMatches(true, 0, token, 0, token.length())) out.add(candidate);
        }
    }
}
