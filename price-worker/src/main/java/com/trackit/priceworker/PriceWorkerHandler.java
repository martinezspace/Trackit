package com.trackit.priceworker;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.ScheduledEvent;

import java.io.IOException;

/** Where the Lambda starts. On your own machine, run the jar instead. */
public class PriceWorkerHandler implements RequestHandler<ScheduledEvent, String> {

    @Override
    public String handleRequest(ScheduledEvent event, Context context) {
        try {
            return PriceUpdater.fromEnvironment(context.getLogger()::log).run();
        } catch (IOException e) {
            //AWS then shows the run as failed
            throw new IllegalStateException("No prices were updated", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Stopped halfway", e);
        }
    }

    public static void main(String[] args) throws Exception {
        System.out.println(PriceUpdater.fromEnvironment(System.out::println).run());
    }
}
