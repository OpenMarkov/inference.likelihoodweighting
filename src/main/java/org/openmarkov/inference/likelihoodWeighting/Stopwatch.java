package org.openmarkov.inference.likelihoodWeighting;

/**
 * An object created to measure time. Be wary that Java's garbage collection and other functions of the JVM
 * will mess with these measures so don't take it very seriously
 */
public class Stopwatch {

    private long startTime = 0; // Time when the stopwatch turns on
    private long stopTime = 0; // Time when the stopwatch pauses of goes of
    private long elapsed = 0; // Time the stopwatch has been running
    private boolean running = false;

    /**
     * Start the counter
     */
    public void on() {
        if (!running) {
            running = true;
            startTime = System.nanoTime();
        }
        else {
            System.out.println("This stopwatch is already running!"); // TODO These messages are only to programmers
        }
    }

    /**
     * Pause the stopwatch and add the time elapsed to a total in {@paramref elapsed}
     */
    public void pause() {
        stopTime = System.nanoTime();  // Before to avoid counting the if execution time
        if (running) {
            elapsed += stopTime - startTime;
            running = false;
        }
        else {
            System.out.println("This stopwatch is not running!");
        }
    }

    /**
     * Stop the stopwatch, return the total and reset the counter
     * @return
     */
    public double off() {
        stopTime = System.nanoTime(); // Before to avoid counting the if and try execution time
        try {
            if (running) {
                elapsed += stopTime - startTime;
                running = false;
            } else {
                System.out.println("This stopwatch is paused or off. It will only be cleared.");
            }
            return millis();

        } finally { // Reset the accumulated time
            elapsed = 0;
        }
    }


    // return the elapsed time in milliseconds
    private double millis() {
        double decimalElapsed = elapsed;
        return decimalElapsed/1000000;
    }


}
