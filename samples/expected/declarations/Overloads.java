package samples.declarations;

/**
 * Overloads follow each other; repair leaves them unless reorder-overloads is on.
 */
class Overloads {
    Overloads() {
    }
    
    void run() {
    }
    
    int size;
    
    void run(int count) {
    }
    
    Overloads(int size) {
    }
}
