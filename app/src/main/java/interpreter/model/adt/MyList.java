package interpreter.model.adt;

import interpreter.exceptions.ADTException;

import java.util.ArrayList;
import java.util.List;

public class MyList<T> implements IList<T> {
    private final ArrayList<T> list= new ArrayList<>();

    @Override
    public synchronized void add(T elem) {
        list.add(elem);
    }
    @Override
    public synchronized T get(int idx) {
        if(idx<0 || idx>=list.size()){
            throw new ADTException("Invalid index, item not in list");
        }
        return list.get(idx);
    }
    @Override
    public synchronized int size() {
        return list.size();
    }

    @Override
    public synchronized List<T> toList() {
        return List.copyOf(list);
    }

    @Override
    public synchronized String toString() { return list.toString(); }
}
