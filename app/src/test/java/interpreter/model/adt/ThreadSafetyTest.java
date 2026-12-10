package interpreter.model.adt;

import interpreter.model.value.IntValue;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

// A5: the shared structures (Heap, Out, FileTable/SymTable) are used by several
// threads at the same time, so their methods are synchronized. These tests run
// many operations in parallel and check that none is lost or duplicated.
class ThreadSafetyTest {
    private static final int N = 2000;

    private <T> List<T> runInParallel(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            var results = new java.util.ArrayList<T>();
            for (Future<T> f : pool.invokeAll(tasks))
                results.add(f.get());
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void parallelAllocationsGiveDifferentAddresses() throws Exception {
        MyHeap heap = new MyHeap();
        List<Callable<Integer>> tasks = IntStream.range(0, N)
                .mapToObj(i -> (Callable<Integer>) () -> heap.allocate(new IntValue(i)))
                .toList();
        Set<Integer> addresses = new HashSet<>(runInParallel(tasks));
        assertEquals(N, addresses.size());                // no address given twice
        assertEquals(N, heap.getContent().size());        // no allocation lost
    }

    @Test
    void parallelPrintsAreNotLost() throws Exception {
        MyList<Integer> out = new MyList<>();
        List<Callable<Boolean>> tasks = IntStream.range(0, N)
                .mapToObj(i -> (Callable<Boolean>) () -> { out.add(i); return true; })
                .toList();
        runInParallel(tasks);
        assertEquals(N, out.size());
        assertEquals(N, new HashSet<>(out.toList()).size());
    }

    @Test
    void parallelPutsInADictionaryAreNotLost() throws Exception {
        MyDictionary<Integer, Integer> dict = new MyDictionary<>();
        List<Callable<Boolean>> tasks = IntStream.range(0, N)
                .mapToObj(i -> (Callable<Boolean>) () -> { dict.put(i, i * 2); return true; })
                .toList();
        runInParallel(tasks);
        assertEquals(N, dict.toMap().size());
        assertEquals(10, dict.lookup(5));
    }
}
