package sk.upjs.ics.orders;

import sk.upjs.ics.parts.Part;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

public record Order(
        Long id, //BIGINT
        Long deviceId,  //BIGINT NOT NULL
        Long customerId,  //BIGINT NOT NULL
        Long technicianId, //BIGINT - moze byt NULL, lebo pri vytvoreni zakazky este nemusi mat technika
        Map<Part, Integer> partsNeeded, // TODO(Treba toto doriesit)
        Double price, // DECIMAL(10,2)
        Integer orderStatus, // INTEGER NOT NULL - ciselnik
        LocalDate dateOfCreation, // DATE NOT NULL
        LocalDate dateOfRepair, // DATE technik uz dokoncil opravu
        LocalDate dateOfCompletion, // DATE zakaznik uz prebral opravene zariadenie
        LocalDate paymentDueDate, // DATE
        String technicianNotes, // TEXT
        String descriptionOfProblem,  // TEXT
        TypeOfService typeOfService // ENUM NOT NULL
) {

    public Order(Long id, Long deviceId, Long customerId, Long technicianId, Map<Part, Integer> partsNeeded, Double price, Integer orderStatus, LocalDate dateOfCreation, LocalDate dateOfRepair, LocalDate dateOfCompletion, LocalDate paymentDueDate, String technicianNotes, String descriptionOfProblem, TypeOfService typeOfService) {
        this.id = id;
        this.deviceId = deviceId;
        this.customerId = customerId;
        this.technicianId = technicianId;
        this.partsNeeded = partsNeeded;
        this.price = price;
        this.orderStatus = orderStatus;
        this.dateOfCreation = dateOfCreation;
        this.dateOfRepair = dateOfRepair;
        this.dateOfCompletion = dateOfCompletion;
        this.paymentDueDate = paymentDueDate;
        this.technicianNotes = technicianNotes;
        this.descriptionOfProblem = descriptionOfProblem;
        this.typeOfService = typeOfService;
    }

    public enum TypeOfService {
        HARDWARE_REPAIR,
        SOFTWARE_REPAIR,
        HARDWARE_AND_SOFTWARE_REPAIR
    }

}
