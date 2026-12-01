package com.javarice.gwds.ui;

import com.javarice.gwds.controller.RiderDeliveryController;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.common.CrudPanel;
import java.util.List;

/**
 * Rider console: the deliveries assigned to this rider and their status updates.
 */
public class RiderConsole extends ConsoleFrame {

    public RiderConsole(Services services, Rider rider) {
        super("Grovia — Rider", services, rider);
    }

    @Override
    protected List<Page> createPages() {
        return List.of(new Page("deliveries", "Deliveries", "My Deliveries", "deliveries", false,
                new CrudPanel<>(new RiderDeliveryController(services, (Rider) user))));
    }
}
