package com.example.app;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.ClientCallable;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.router.Route;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;

@Route("")
public class MainView extends VerticalLayout {

    private final PersonRepository personRepository;
    private final Grid<Person> grid = new Grid<>(Person.class);

    private final Map<String, String> rawDateValues = new HashMap<>();
    private boolean validationModeEnabled = true;
    DatePicker dob;
    private final Span displaySpan = new Span("Entered date value is: ");

    public MainView(@Autowired PersonRepository personRepository) {
        this.personRepository = personRepository;

        TextField firstNameField = new TextField("First Name");
        TextField lastNameField = new TextField("Last Name");

        dob = new DatePicker("Date of Birth");
        DatePicker.DatePickerI18n datePickerI18n = new DatePicker.DatePickerI18n();
        datePickerI18n.setDateFormat("yyyy-MM-dd");
        dob.setI18n(datePickerI18n);

        Binder<Person> binder = new Binder<>(Person.class);

        binder.forField(firstNameField)
                .asRequired("First Name is required")
                .bind("firstName");

        binder.forField(lastNameField)
                .asRequired("Last Name is required")
                .bind("lastName");

        binder.forField(dob)
                .asRequired("Date of birth is required in YYYY-MM-DD format.")
                .bind("dob");

        Button addButton = new Button("Add", event -> {
            Person person = new Person();
            if(binder.writeBeanIfValid(person)){
                personRepository.save(person);
                updateGrid();
                binder.readBean(new Person());// used to clear the form.
            }
        });

        HorizontalLayout horizontalLayout = new HorizontalLayout();
        horizontalLayout.add(firstNameField, lastNameField, dob);
        add(horizontalLayout, addButton, displaySpan, grid);

        grid.setColumns("firstName", "lastName", "dob");
        grid.getColumnByKey("dob").setHeader("Date of Birth");

        grid.addComponentColumn(person -> {
           Button deleteButton = new Button("Delete");
           deleteButton.addClickListener(e->{
               personRepository.deleteById(person.getId());
               updateGrid();
           });
           return deleteButton;
        }).setHeader("Delete");
        updateGrid();
    }

    private void updateGrid() {
        grid.setItems(personRepository.findAll());
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        addLiveKeyListenerToDateField(dob, "dob");
    }

    public void addLiveKeyListenerToDateField(DatePicker datePicker, String fieldId) {
        datePicker.getElement().setAttribute("data-field-id", fieldId);


        getElement().executeJs(
                "const fieldId = $0.getAttribute('data-field-id');" +
                        "let attempt = 0;" +
                        "const maxAttempts = 10;" +
                        "const intervalId = setInterval(() => {" +
                        "  function findInput(node) {" +
                        "    if (!node) return null;" +
                        "    if (node.tagName === 'INPUT') return node;" +
                        "    if (node.shadowRoot) {" +
                        "      const input = findInput(node.shadowRoot);" +
                        "      if (input) return input;" +
                        "    }" +
                        "    for (const child of node.children) {" +
                        "      const input = findInput(child);" +
                        "      if (input) return input;" +
                        "    }" +
                        "    return null;" +
                        "  }" +
                        "  const inputField = findInput($0);" +
                        "  if (inputField) {" +
                        "    clearInterval(intervalId);" +
                        "    inputField.addEventListener('blur', function(e) {" +
                        "      const typedValue = e.target.value;" +
                        "      $1.$server.updateMessage(typedValue, fieldId);" +
                        "    });" +
                        "    console.log('✅ Input field found and listener added');" +
                        "  } else if (++attempt >= maxAttempts) {" +
                        "    clearInterval(intervalId);" +
                        "    console.log('❌ Could not find input field after retries');" +
                        "  }" +
                        "}, 300);",
                datePicker.getElement(),
                getElement()
        );

    }

    @ClientCallable
    public void updateMessage(String typedValue, String fieldId) {
        System.out.println("updateMessage called: " + fieldId + " = " + typedValue);
        rawDateValues.put(fieldId, typedValue);
        if("dob".equals(fieldId)){
            displaySpan.setText("Entered date value is: " + typedValue);
            validateDate(typedValue.trim(), dob);
        }
        if (validationModeEnabled) {
            if ("dob".equals(fieldId)) {
                validateDate(typedValue.trim(), dob);
            }
        }
    }

    public boolean validateDate(String trimmed, DatePicker datePicker) {
        if (trimmed == null || trimmed.isEmpty()) {
            datePicker.getElement().removeAttribute("invalid");
            datePicker.getElement().removeAttribute("error-message");
            return true;
        }

        try {
            LocalDate parsedDate = LocalDate.parse(trimmed);
            datePicker.setValue(parsedDate);
            datePicker.getElement().removeAttribute("invalid");
            datePicker.getElement().removeAttribute("error-message");
            return true;
        } catch (DateTimeParseException e) {
            datePicker.getElement().setAttribute("invalid", "true");
            datePicker.getElement().setAttribute("error-message", "Date format not recognized");
            return false;
        }
    }

    public boolean validateDateFieldsOnSave() {
        return validateDate(rawDateValues.getOrDefault("dob", "").trim(), dob);
    }
}
