import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.nio.file.*;

/**
 * DriveWay Rentals - integrated console vehicle rental management system.
 * Java 8 compatible. Data is saved locally in rental_data.ser.
 */
public class VehicleRentalSystem {
    private static final Scanner SC = new Scanner(System.in);
    private static final double TAX_RATE = 0.05;
    private static final String DATA_FILE = "rental_data.ser";
    private static final String ADMIN_USER = "admin";
    private static final String ADMIN_PASS = "admin123";
    private static final int MAX_RENTAL_DAYS = 365;
    private static SystemData data;

    enum VehicleCategory { CAR, BIKE }
    enum VehicleStatus { AVAILABLE, RENTED, UNDER_MAINTENANCE, UNAVAILABLE, REMOVED }
    enum RentalStatus { ACTIVE, RETURNED }
    enum PaymentMethod { CASH, UPI, CARD }

    static abstract class Vehicle implements Serializable {
        private static final long serialVersionUID = 1L;
        String id, model, subtype, transmission, fuel;
        double dailyRate, batteryKWh;
        VehicleStatus status;
        boolean active = true;
        Vehicle(String id, String model, String subtype, String transmission, String fuel, double rate) {
            this.id=id; this.model=model; this.subtype=subtype; this.transmission=transmission;
            this.fuel=fuel; this.dailyRate=rate; this.batteryKWh=0; this.status=VehicleStatus.AVAILABLE;
        }
        abstract VehicleCategory category();
        abstract String extraDetails();
        abstract void displayDetails();
        double calculateRent(int days) { return dailyRate * days; }
        String statusText() { return status.toString().replace('_',' '); }
    }
    static class Car extends Vehicle {
        private static final long serialVersionUID = 1L;
        int seats;
        Car(String id, String model, String subtype, String transmission, String fuel, int seats, double rate) {
            super(id,model,subtype,transmission,fuel,rate); this.seats=seats;
        }
        VehicleCategory category(){ return VehicleCategory.CAR; }
        String extraDetails(){ return "Seats: " + seats + ("Electric".equalsIgnoreCase(fuel) && batteryKWh>0 ? " | Battery: "+batteryKWh+" kWh" : ""); }
        void displayDetails(){ printVehicleDetails(this); }
    }
    static class Bike extends Vehicle {
        private static final long serialVersionUID = 1L;
        int engineCC;
        Bike(String id, String model, String subtype, String transmission, String fuel, int engineCC, double rate) {
            super(id,model,subtype,transmission,fuel,rate); this.engineCC=engineCC;
        }
        VehicleCategory category(){ return VehicleCategory.BIKE; }
        String extraDetails(){ return "Electric".equalsIgnoreCase(fuel) ? (batteryKWh>0?"Battery: "+batteryKWh+" kWh":"Electric vehicle") : "Engine: " + engineCC + " CC"; }
        void displayDetails(){ printVehicleDetails(this); }
    }
    static class Customer implements Serializable {
        private static final long serialVersionUID = 1L;
        String id, name, phone, email;
        Customer(String id, String name, String phone, String email){ this.id=id; this.name=name; this.phone=phone; this.email=email; }
    }
    static class Rental implements Serializable {
        private static final long serialVersionUID = 1L;
        String id, customerId, vehicleId, customerName, phone, email, vehicleModel, bookedAt, returnedAt, pickupDate, expectedReturnDate;
        int days;
        double dailyRate, baseAmount, tax, total;
        RentalStatus status = RentalStatus.ACTIVE;
        Rental(String id, Customer c, Vehicle v, int days, String pickupDate) {
            this.id=id; customerId=c.id; vehicleId=v.id; customerName=c.name; phone=c.phone; email=c.email; vehicleModel=v.model;
            this.days=days; this.pickupDate=pickupDate; this.expectedReturnDate=calculateReturnDate(pickupDate,days); dailyRate=v.dailyRate; baseAmount=roundMoney(v.calculateRent(days)); tax=roundMoney(baseAmount*TAX_RATE); total=roundMoney(baseAmount+tax);
            bookedAt=now();
        }
    }
    static class Payment implements Serializable {
        private static final long serialVersionUID = 1L;
        String id, rentalId, paidAt;
        PaymentMethod method;
        double amount;
        Payment(String id, String rentalId, double amount, PaymentMethod method){ this.id=id; this.rentalId=rentalId; this.amount=amount; this.method=method; paidAt=now(); }
    }
    static class Feedback implements Serializable {
        private static final long serialVersionUID = 1L;
        String rentalId, customerName, vehicleModel, comments, submittedAt;
        int rating;
        Feedback(String rentalId, String name, String model, int rating, String comments){
            this.rentalId=rentalId; customerName=name; vehicleModel=model; this.rating=rating; this.comments=comments; submittedAt=now();
        }
    }
    static class SystemData implements Serializable {
        private static final long serialVersionUID = 1L;
        ArrayList<Vehicle> vehicles = new ArrayList<Vehicle>();
        ArrayList<Customer> customers = new ArrayList<Customer>();
        ArrayList<Rental> rentals = new ArrayList<Rental>();
        ArrayList<Payment> payments = new ArrayList<Payment>();
        ArrayList<Feedback> feedback = new ArrayList<Feedback>();
        int vehicleCounter=101, bikeCounter=101, customerCounter=101, rentalCounter=1001, paymentCounter=2001;
    }

    public static void main(String[] args) {
        data = loadData();
        seedIfEmpty();
        System.out.println("\n============================================================");
        System.out.println("              DRIVEWAY RENTALS - SYSTEM");
        System.out.println("============================================================");
        try {
            mainMenu();
        } catch (NoSuchElementException eof) {
            System.out.println("\nInput ended. Exiting safely.");
        }
        saveData();
        System.out.println("\nThank you for using DriveWay Rentals. Goodbye!");
    }

    private static SystemData loadData() {
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(DATA_FILE))) {
            Object obj=in.readObject(); if(obj instanceof SystemData) return (SystemData)obj;
        } catch (FileNotFoundException e) { /* first run */ }
        catch (Exception e) {
            System.out.println("Saved data could not be loaded. The original file will be preserved as a backup.");
            try { Path original=Paths.get(DATA_FILE); if(Files.exists(original)) Files.move(original,Paths.get(DATA_FILE+".corrupt."+System.currentTimeMillis()),StandardCopyOption.REPLACE_EXISTING); }
            catch(IOException backupError){System.out.println("Backup warning: "+backupError.getMessage());}
        }
        return new SystemData();
    }
    private static void saveData() {
        Path target=Paths.get(DATA_FILE), temp=Paths.get(DATA_FILE+".tmp");
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(temp.toFile()))) { out.writeObject(data); out.flush(); }
        catch(IOException e) { System.out.println("Warning: Could not write system data: " + e.getMessage()); return; }
        try { Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE); }
        catch(AtomicMoveNotSupportedException e){try{Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING);}catch(IOException moveError){System.out.println("Warning: Could not finalize save: "+moveError.getMessage());}}
        catch(IOException e){System.out.println("Warning: Could not finalize save: "+e.getMessage());}
    }
    private static void seedIfEmpty() {
        // Balanced demonstration fleet distributed across every budget tier.
        // Fresh installs receive the complete sample fleet; existing databases
        // receive only missing sample IDs so user records and rentals are preserved.
        if(data.vehicles.isEmpty()) {
            addDemoFleet();
            data.vehicleCounter=111; data.bikeCounter=111; saveData(); return;
        }
        addMissingDemoVehicles();
        data.vehicleCounter=Math.max(data.vehicleCounter,111);
        data.bikeCounter=Math.max(data.bikeCounter,111);
        saveData();
    }

    private static void addDemoFleet() {
        data.vehicles.add(new Car("CAR101","Maruti Swift","Hatchback","Manual","Petrol",5,1500));
        data.vehicles.add(new Car("CAR102","Hyundai i20","Hatchback","Manual","Petrol",5,1700));
        data.vehicles.add(new Car("CAR103","Tata Tiago","Hatchback","Manual","Petrol",5,1300));
        data.vehicles.add(new Car("CAR104","Toyota Innova","MPV","Manual","Diesel",7,3000));
        data.vehicles.add(new Car("CAR105","Maruti Wagon R","Hatchback","Manual","Petrol",5,900));
        data.vehicles.add(new Car("CAR106","Honda City","Sedan","Automatic","Petrol",5,2200));
        data.vehicles.add(new Car("CAR107","Hyundai Creta","SUV","Automatic","Petrol",5,2800));
        data.vehicles.add(new Car("CAR108","Toyota Fortuner","SUV","Automatic","Diesel",7,6000));
        data.vehicles.add(new Car("CAR109","Maruti Dzire","Sedan","Manual","Petrol",5,1800));
        data.vehicles.add(new Car("CAR110","Tata Nexon","SUV","Manual","Petrol",5,2500));
        data.vehicles.add(new Bike("BIKE101","Honda Activa","Scooter","Automatic","Petrol",110,500));
        data.vehicles.add(new Bike("BIKE102","Bajaj Pulsar","Commuter Bike","Manual","Petrol",150,700));
        data.vehicles.add(new Bike("BIKE103","TVS Jupiter","Scooter","Automatic","Petrol",110,450));
        data.vehicles.add(new Bike("BIKE104","Royal Enfield Classic","Cruiser","Manual","Petrol",350,1200));
        data.vehicles.add(new Bike("BIKE105","TVS Apache","Sports Bike","Manual","Petrol",160,1600));
        data.vehicles.add(new Bike("BIKE106","KTM Duke","Sports Bike","Manual","Petrol",250,2500));
        data.vehicles.add(new Bike("BIKE107","Royal Enfield Himalayan","Adventure Bike","Manual","Petrol",450,2800));
        data.vehicles.add(new Bike("BIKE108","BMW G 310 R","Sports Bike","Manual","Petrol",310,3500));
        data.vehicles.add(new Bike("BIKE109","Yamaha R15","Sports Bike","Manual","Petrol",155,2000));
        Bike ather = new Bike("BIKE110","Ather 450X","Electric Scooter","Automatic","Electric",0,900);
        ather.batteryKWh=3.7; data.vehicles.add(ather);
    }

    private static void addMissingDemoVehicles() {
        if(findVehicleById("CAR103")==null)data.vehicles.add(new Car("CAR103","Tata Tiago","Hatchback","Manual","Petrol",5,1300));
        if(findVehicleById("CAR104")==null)data.vehicles.add(new Car("CAR104","Toyota Innova","MPV","Manual","Diesel",7,3000));
        if(findVehicleById("BIKE103")==null)data.vehicles.add(new Bike("BIKE103","TVS Jupiter","Scooter","Automatic","Petrol",110,450));
        if(findVehicleById("BIKE104")==null)data.vehicles.add(new Bike("BIKE104","Royal Enfield Classic","Cruiser","Manual","Petrol",350,1200));
        if(findVehicleById("CAR105")==null)data.vehicles.add(new Car("CAR105","Maruti Wagon R","Hatchback","Manual","Petrol",5,900));
        if(findVehicleById("CAR106")==null)data.vehicles.add(new Car("CAR106","Honda City","Sedan","Automatic","Petrol",5,2200));
        if(findVehicleById("CAR107")==null)data.vehicles.add(new Car("CAR107","Hyundai Creta","SUV","Automatic","Petrol",5,2800));
        if(findVehicleById("CAR108")==null)data.vehicles.add(new Car("CAR108","Toyota Fortuner","SUV","Automatic","Diesel",7,6000));
        if(findVehicleById("CAR109")==null)data.vehicles.add(new Car("CAR109","Maruti Dzire","Sedan","Manual","Petrol",5,1800));
        if(findVehicleById("CAR110")==null)data.vehicles.add(new Car("CAR110","Tata Nexon","SUV","Manual","Petrol",5,2500));
        if(findVehicleById("BIKE105")==null)data.vehicles.add(new Bike("BIKE105","TVS Apache","Sports Bike","Manual","Petrol",160,1600));
        if(findVehicleById("BIKE106")==null)data.vehicles.add(new Bike("BIKE106","KTM Duke","Sports Bike","Manual","Petrol",250,2500));
        if(findVehicleById("BIKE107")==null)data.vehicles.add(new Bike("BIKE107","Royal Enfield Himalayan","Adventure Bike","Manual","Petrol",450,2800));
        if(findVehicleById("BIKE108")==null)data.vehicles.add(new Bike("BIKE108","BMW G 310 R","Sports Bike","Manual","Petrol",310,3500));
        if(findVehicleById("BIKE109")==null)data.vehicles.add(new Bike("BIKE109","Yamaha R15","Sports Bike","Manual","Petrol",155,2000));
        if(findVehicleById("BIKE110")==null){Bike ather=new Bike("BIKE110","Ather 450X","Electric Scooter","Automatic","Electric",0,900);ather.batteryKWh=3.7;data.vehicles.add(ather);}
    }

    private static void mainMenu() {
        while(true) {
            boxTitle("DRIVEWAY RENTALS");
            printMenu(new String[]{"1. Customer Portal", "2. Administrator Login", "3. Exit"});
            int choice=readInt("Enter your choice: ",1,3);
            if(choice==1) customerPortal(); else if(choice==2) adminLogin(); else return;
        }
    }

    private static void customerPortal() {
        while (true) {
            boxTitle("CUSTOMER PORTAL");
            printMenu(new String[]{"1. Rent a Vehicle", "2. View Available Vehicles", "3. Search Vehicles", "4. My Bookings", "5. Return a Vehicle", "6. Help / Rental Information", "0. Back to Main Menu"});
            int choice=readInt("Enter your choice: ",0,6);
            switch(choice){
                case 1: exploreAndRent(); pause("Customer Portal"); break;
                case 2: viewCustomerAvailableVehicles(); pause("Customer Portal"); break;
                case 3: customerSearchVehicles(); pause("Customer Portal"); break;
                case 4: myBookings(); break;
                case 5: returnVehicle(); pause("Customer Portal"); break;
                case 6: rentalHelp(); pause("Customer Portal"); break;
                case 0: return;
            }
        }
    }

    private static void viewCustomerAvailableVehicles(){boxTitle("AVAILABLE VEHICLES");displayVehicleTable(filterVehicles(null,Double.MAX_VALUE,"ANY","ANY","ANY",0,0));}
    private static void customerSearchVehicles() {
        boxTitle("SEARCH AVAILABLE VEHICLES");
        System.out.println("1. Search by Vehicle ID\n2. Search by Model\n3. Search by Category\n0. Back");
        int choice=readInt("Choose: ",0,3);
        if(choice==0)return;
        ArrayList<Vehicle> matches=new ArrayList<Vehicle>();
        if(choice==1){Vehicle v=findVehicleById(readNonEmpty("Vehicle ID: "));if(v!=null&&v.active&&v.status==VehicleStatus.AVAILABLE)matches.add(v);}
        else if(choice==2){String q=readNonEmpty("Model name contains: ").toLowerCase(Locale.ROOT);for(Vehicle v:data.vehicles)if(v.active&&v.status==VehicleStatus.AVAILABLE&&v.model.toLowerCase(Locale.ROOT).contains(q))matches.add(v);}
        else{System.out.println("1. Cars\n2. Bikes");VehicleCategory category=readInt("Category: ",1,2)==1?VehicleCategory.CAR:VehicleCategory.BIKE;for(Vehicle v:data.vehicles)if(v.active&&v.status==VehicleStatus.AVAILABLE&&v.category()==category)matches.add(v);}
        sortByPrice(matches);
        displayVehicleTable(matches);
        if(matches.isEmpty()){System.out.println("No available vehicles matched your search. Try another search or browse the rental menu.");return;}
        String id=readOptional("Enter Vehicle ID to view details, or press Enter to return: ");
        if(!id.isEmpty()){Vehicle v=null;for(Vehicle candidate:matches)if(candidate.id.equalsIgnoreCase(id)){v=candidate;break;}if(v!=null)v.displayDetails();else System.out.println("That ID is not in these search results.");}
    }
    private static void rentalHelp(){boxTitle("RENTAL INFORMATION");System.out.println("Prices are per day. A 5% tax is added to the rental subtotal.\nBooking is confirmed only after you approve the summary.\nPayment is collected at the counter after the vehicle is returned.\nKeep your Rental ID and registered phone number for lookup and return.\nRented, unavailable, removed, or maintenance vehicles cannot be booked.");}

    // CUSTOMER FLOW: CATEGORY -> BUDGET CEILING -> VEHICLE -> BOOKING.
    // Each budget tier is a maximum price; all cheaper vehicles are included automatically.
    private static void exploreAndRent() {
        searchLoop: while (true) {
            boxTitle("FIND YOUR VEHICLE");
            System.out.println("1. Cars\n2. Bikes\n3. All Vehicles\n0. Back");
            int categoryChoice = readInt("Choose category: ", 0, 3);
            if (categoryChoice == 0) return;
            VehicleCategory category = categoryChoice == 1 ? VehicleCategory.CAR : categoryChoice == 2 ? VehicleCategory.BIKE : null;
            double[] budget = chooseBudgetRange();
            if (budget == null) continue;
            ArrayList<Vehicle> matches = getAvailableByCategoryBudget(category, 0, budget[1]);
            sortByPrice(matches);
            String budgetLabel = budgetRangeLabel(budget[0], budget[1]);
            while (true) {
                if (matches.isEmpty()) {
                    boxTitle("NO VEHICLES WITHIN THIS BUDGET");
                    System.out.println("Category: " + categoryLabel(category));
                    System.out.println("Selected budget: " + budgetLabel);
                    System.out.println("No available vehicle is priced within this maximum budget.");
                    ArrayList<Vehicle> alternatives = getAvailableByCategoryBudget(category, budget[1] + 0.01, Double.MAX_VALUE);
                    sortByPrice(alternatives);
                    alternatives = closestAlternatives(alternatives);
                    if (!alternatives.isEmpty()) {
                        System.out.println("\nClosest available alternatives (above your budget):");
                        displayVehicleTable(alternatives);
                        System.out.println("\n1. Choose from these alternatives\n2. Change Budget\n3. Change Vehicle Category\n4. Browse All Available Vehicles\n0. Back");
                    } else {
                        System.out.println("There are currently no available vehicles in this category.");
                        System.out.println("\n1. Change Budget\n2. Change Vehicle Category\n3. Browse All Available Vehicles\n0. Back");
                    }
                    int action = readInt("Choose: ", 0, alternatives.isEmpty() ? 3 : 4);
                    if (action == 0) return;
                    if (alternatives.isEmpty()) {
                        if (action == 1) break;
                        if (action == 2) continue searchLoop;
                        category = null; budget = new double[]{0, Double.MAX_VALUE}; budgetLabel = "No Budget Limit";
                        matches = getAvailableByCategoryBudget(null, 0, Double.MAX_VALUE); sortByPrice(matches); continue;
                    }
                    if (action == 2) break;
                    if (action == 3) continue searchLoop;
                    if (action == 4) { category = null; budget = new double[]{0, Double.MAX_VALUE}; budgetLabel = "No Budget Limit"; matches = getAvailableByCategoryBudget(null,0,Double.MAX_VALUE); sortByPrice(matches); continue; }
                    if (action == 1) {
                        Vehicle selected = selectVehicle(alternatives);
                        if (selected == null) continue;
                        if (bookingFlow(selected)) return;
                        matches = getAvailableByCategoryBudget(category, 0, budget[1]); sortByPrice(matches); continue;
                    }
                } else {
                    boxTitle("AVAILABLE VEHICLES");
                    System.out.println("Category: " + categoryLabel(category));
                    System.out.println("Budget: " + budgetLabel);
                    System.out.println("Found " + matches.size() + " vehicle(s). Listed from lowest to highest daily rate.\n");
                    displayVehicleTable(matches);
                    System.out.println("\n1. Choose Vehicle\n2. Compare Vehicles\n3. Change Budget\n4. Change Category\n5. Browse All Available Vehicles\n0. Back");
                    int action = readInt("Choose: ", 0, 5);
                    if (action == 0) return;
                    if (action == 3) break;
                    if (action == 4) continue searchLoop;
                    if (action == 5) { category = null; budget = new double[]{0, Double.MAX_VALUE}; budgetLabel = "No Budget Limit"; matches = getAvailableByCategoryBudget(null,0,Double.MAX_VALUE); sortByPrice(matches); continue; }
                    if (action == 2) { compareVehicles(matches); continue; }
                    if (action == 1) {
                        Vehicle selected = selectVehicle(matches);
                        if (selected == null) continue;
                        if (bookingFlow(selected)) return;
                        matches = getAvailableByCategoryBudget(category, 0, budget[1]); sortByPrice(matches); continue;
                    }
                }
            }
        }
    }

    private static String categoryLabel(VehicleCategory category) {
        return category == null ? "All Vehicles" : category == VehicleCategory.CAR ? "Cars" : "Bikes";
    }

    private static ArrayList<Vehicle> closestAlternatives(ArrayList<Vehicle> available) {
        ArrayList<Vehicle> candidates = new ArrayList<Vehicle>(available);
        sortByPrice(candidates);
        if (candidates.size() > 6) return new ArrayList<Vehicle>(candidates.subList(0, 6));
        return candidates;
    }

    private static ArrayList<Vehicle> getAvailableByCategoryBudget(VehicleCategory category, double min, double max) {
        ArrayList<Vehicle> result = new ArrayList<Vehicle>();
        for (Vehicle v : data.vehicles) if (v.active && v.status == VehicleStatus.AVAILABLE &&
                (category == null || v.category() == category) && v.dailyRate >= min && v.dailyRate <= max) result.add(v);
        return result;
    }

    private static double[] chooseBudgetRange() {
        boxTitle("CHOOSE YOUR DAILY BUDGET");
        System.out.println("Each option shows vehicles at or below the selected daily price.\n");
        System.out.println("  1  |  Up to Rs. 500/day\n  2  |  Up to Rs. 1,000/day\n  3  |  Up to Rs. 1,500/day\n  4  |  Up to Rs. 2,000/day\n  5  |  Up to Rs. 3,000/day\n  6  |  No limit\n  7  |  Custom budget\n  0  |  Back");
        int n = readInt("Select budget: ", 0, 7);
        switch (n) {
            case 0: return null;
            case 1: return new double[]{0, 500};
            case 2: return new double[]{0, 1000};
            case 3: return new double[]{0, 1500};
            case 4: return new double[]{0, 2000};
            case 5: return new double[]{0, 3000};
            case 6: return new double[]{0, Double.MAX_VALUE};
            default: return new double[]{0, readDouble("Maximum daily budget (Rs.): ", 1, 100000000)};
        }
    }

    private static String budgetRangeLabel(double min, double max) {
        if (max == 500) return "Up to Rs. 500/day";
        if (max == 1000) return "Up to Rs. 1,000/day";
        if (max == 1500) return "Up to Rs. 1,500/day";
        if (max == 2000) return "Up to Rs. 2,000/day";
        if (max == 3000) return "Up to Rs. 3,000/day";
        if (max == Double.MAX_VALUE) return "No Budget Limit";
        return "Up to " + money(max) + "/day";
    }

    private static void sortByPrice(List<Vehicle> vehicles) {
        Collections.sort(vehicles, new Comparator<Vehicle>() {
            public int compare(Vehicle a, Vehicle b) { int c = Double.compare(a.dailyRate,b.dailyRate); return c != 0 ? c : a.id.compareToIgnoreCase(b.id); }
        });
    }

    private static ArrayList<Vehicle> filterVehicles(VehicleCategory category,double budget,String subtype,String transmission,String fuel,int minSeats,int maxCC) {
        ArrayList<Vehicle> result=new ArrayList<Vehicle>();
        for(Vehicle v:data.vehicles) {
            if(!v.active || v.status!=VehicleStatus.AVAILABLE)continue;
            if(category!=null && v.category()!=category)continue;
            if(v.dailyRate>budget)continue;
            if(!"ANY".equalsIgnoreCase(subtype) && !v.subtype.equalsIgnoreCase(subtype))continue;
            if(!"ANY".equalsIgnoreCase(transmission) && !v.transmission.equalsIgnoreCase(transmission))continue;
            if(v.category()==VehicleCategory.CAR && !"ANY".equalsIgnoreCase(fuel) && !v.fuel.equalsIgnoreCase(fuel))continue;
            if(v instanceof Car && minSeats>0 && ((Car)v).seats<minSeats)continue;
            if(v instanceof Bike && maxCC>0 && ((Bike)v).engineCC>maxCC)continue;
            result.add(v);
        }
        return result;
    }
    private static String chooseSubtype(VehicleCategory category,boolean admin) {
        String[] choices=category==VehicleCategory.CAR?new String[]{"Hatchback","Sedan","SUV","Luxury Car","Sports Car","Convertible","Other"}:new String[]{"Scooter","Commuter Bike","Sports Bike","Cruiser","Adventure Bike","Superbike","Other"};
        System.out.println("\nSelect "+(category==VehicleCategory.CAR?"car":"bike")+" type:");
        for(int i=0;i<choices.length;i++)System.out.println((i+1)+". "+choices[i]);
        if(!admin)System.out.println((choices.length+1)+". Any Type");
        System.out.println((choices.length+(admin?1:2))+". Back");
        int n=readInt("Select: ",1,choices.length+(admin?1:2));
        if(n==choices.length+(admin?1:2))return "BACK";
        if(!admin && n==choices.length+1)return "ANY";
        if(n==choices.length)return "Other";
        return choices[n-1];
    }
    private static String chooseTransmission(boolean any) {
        System.out.println("\nTransmission:\n1. Manual\n2. Automatic"+(any?"\n3. Any":""));
        int n=readInt("Select: ",1,any?3:2); return n==1?"Manual":n==2?"Automatic":"ANY";
    }
    private static String chooseFuel(boolean any) {
        System.out.println("\nFuel Type:\n1. Petrol\n2. Diesel\n3. Electric\n4. Hybrid\n5. Other"+(any?"\n6. Any":""));
        int n=readInt("Select: ",1,any?6:5); String[] f={"Petrol","Diesel","Electric","Hybrid","Other"}; return n==6?"ANY":f[n-1];
    }
    private static Vehicle selectVehicle(ArrayList<Vehicle> list) {
        if (list == null || list.isEmpty()) { System.out.println("There are no vehicles to select."); return null; }
        while (true) {
            String input = readOptional("Enter Vehicle ID (0 = back): ").trim();
            if (input.equals("0")) return null;
            Vehicle v = null;
            for (Vehicle candidate : list) if (candidate.id.equalsIgnoreCase(input)) { v = candidate; break; }
            if (v == null) System.out.println("That Vehicle ID is not in the displayed results. Please try again.");
            if (v == null) continue;
            if (!v.active || v.status != VehicleStatus.AVAILABLE) { System.out.println("This vehicle is no longer available. Please refresh your search."); return null; }
            v.displayDetails();
            if (askYesNo("Proceed with this vehicle? (Y/N): ")) return v;
            System.out.println("You can choose another vehicle or enter 0 to go back.");
        }
    }
    private static void compareVehicles(ArrayList<Vehicle> list) {
        if(list.size()<2){System.out.println("At least two matching vehicles are needed for comparison.");return;}
        System.out.println("\nChoose two vehicles to compare:");
        for(int i=0;i<list.size();i++)System.out.printf("%d. %s - %s (%s)%n",i+1,list.get(i).id,list.get(i).model,money(list.get(i).dailyRate));
        int a=readInt("Choose first vehicle number: ",1,list.size()); int b=readInt("Choose second vehicle number: ",1,list.size());
        if(a==b){System.out.println("Please select two different vehicles.");return;}
        Vehicle x=list.get(a-1), y=list.get(b-1);
        ArrayList<String[]> rows=new ArrayList<String[]>();
        rows.add(new String[]{"Category",x.category().toString(),y.category().toString()});
        rows.add(new String[]{"Type",x.subtype,y.subtype});
        rows.add(new String[]{"Transmission",x.transmission,y.transmission});
        rows.add(new String[]{"Fuel / Energy",x.fuel,y.fuel});
        rows.add(new String[]{"Specifications",x.extraDetails(),y.extraDetails()});
        rows.add(new String[]{"Daily Rate",money(x.dailyRate),money(y.dailyRate)});
        printTable(new String[]{"FEATURE",x.model,y.model},rows);
    }
    private static boolean bookingFlow(Vehicle v) {
        if(v==null||!v.active||v.status!=VehicleStatus.AVAILABLE){System.out.println("Sorry, this vehicle is no longer available.");return false;}
        String pickupDate=readRentalDate("Rental start date (DD-MM-YYYY): ");
        int days=readInt("Rental duration in days (1-"+MAX_RENTAL_DAYS+"): ",1,MAX_RENTAL_DAYS);
        String name=readNonEmpty("Customer full name: ").replaceAll("\\s+"," ");
        String phone=readPhone("Phone number (10 digits): ");
        String email=readEmailOptional("Email (optional): ");
        Customer existing=findCustomerByPhone(phone);
        Customer staged=existing==null?new Customer("PREVIEW",name,phone,email):new Customer(existing.id,name,phone,email);
        Rental preview=new Rental("PREVIEW",staged,v,days,pickupDate);printBookingSummary(preview);
        if(!askYesNo("Confirm booking? (Y/N): ")){System.out.println("Booking cancelled. No booking or customer record was created.");return false;}
        if(!v.active||v.status!=VehicleStatus.AVAILABLE){System.out.println("Vehicle availability changed. Please select another vehicle.");return false;}
        Customer customer=existing;if(customer==null){customer=new Customer(nextCustomerId(),name,phone,email);data.customers.add(customer);}else{customer.name=name;if(!email.isEmpty())customer.email=email;}
        Rental rental=new Rental(nextRentalId(),customer,v,days,pickupDate);data.rentals.add(rental);v.status=VehicleStatus.RENTED;saveData();printBookingReceipt(rental);return true;
    }


    // CUSTOMER BOOKINGS / RETURNS
    private static void myBookings() {
        String phone=readPhone("Enter your registered 10-digit phone number: ");
        ArrayList<Rental> mine=new ArrayList<Rental>();
        for(Rental r:data.rentals)if(r.phone.equals(phone))mine.add(r);
        if(mine.isEmpty()){messageBox("NO BOOKINGS","No bookings found for this phone number.");pause("Customer Portal");return;}
        boxTitle("MY BOOKINGS");
        displayRentalTable(mine);
        while(true){
            System.out.println("\n1. View Rental Details\n2. Return an Active Rental\n3. Search by Rental ID\n0. Exit My Bookings");
            int n=readInt("Choose: ",0,3);
            if(n==0)return;
            if(n==1){String id=readNonEmpty("Rental ID: ");Rental r=findRental(id);if(r!=null&&r.phone.equals(phone))displayRentalDetails(r);else messageBox("NOT FOUND","Rental not found for this phone number.");pause("My Bookings");}
            else if(n==2){
                String id=readNonEmpty("Rental ID to return: ");
                Rental r=findRental(id);
                if(r!=null&&r.phone.equals(phone)){
                    if(processReturn(r)){
                        // A completed return is terminal for this task. ENTER exits directly to Customer Portal.
                        pause("Customer Portal");
                        return;
                    }
                    // If the customer cancels or a return cannot be completed, keep them in My Bookings.
                    pause("My Bookings");
                }else {messageBox("NOT FOUND","Rental not found for this phone number.");pause("My Bookings");}
            }
            else if(n==3){String id=readNonEmpty("Rental ID: ");Rental r=findRental(id);if(r!=null&&r.phone.equals(phone))displayRentalDetails(r);else messageBox("NOT FOUND","Rental not found for this phone number.");pause("My Bookings");}
        }
    }
    private static void returnVehicle(){String id=readNonEmpty("Enter Rental ID: ");Rental r=findRental(id);if(r==null){System.out.println("Rental ID not found.");return;}String phone=readPhone("Verify registered 10-digit phone number: ");if(!r.phone.equals(phone)){System.out.println("Phone number does not match this rental. Return denied.");return;}processReturn(r);}
    private static boolean processReturn(Rental r){
        if(r.status!=RentalStatus.ACTIVE){messageBox("RETURN ALREADY COMPLETED","This rental has already been returned.\nReturn date: "+r.returnedAt+"\nPayment status: "+paymentStatus(r.id)+"\nAmount due: "+money(r.total));return true;}
        displayRentalDetails(r);
        if(!askYesNo("Confirm vehicle return? (Y/N): ")){messageBox("RETURN CANCELLED","No changes were made. The vehicle remains rented.");return false;}
        Vehicle v=findVehicleById(r.vehicleId);if(v==null){messageBox("RETURN FAILED","Vehicle record is missing. Return was not recorded; contact admin.");return false;}if(v.status!=VehicleStatus.RENTED){messageBox("RETURN FAILED","Vehicle status conflicts with this active rental. Return was not recorded; contact admin.");return false;}r.status=RentalStatus.RETURNED;r.returnedAt=now();v.status=VehicleStatus.AVAILABLE;saveData();
        System.out.println("\nVehicle return successfully recorded.");
        if(!hasFeedback(r.id)){
            int rating=readInt("Rate your experience (1=Poor, 5=Excellent): ",1,5);
            String comments="";if(askYesNo("Would you like to leave comments? (Y/N): "))comments=readOptional("Feedback: ");
            data.feedback.add(new Feedback(r.id,r.customerName,r.vehicleModel,rating,comments));saveData();System.out.println("Thank you for your feedback!");
        }
        printReturnSummary(r);
        System.out.println();
        boxTitle("PAYMENT AT COUNTER");
        printField("Rental ID",r.id);printField("Amount Due",money(r.total));printField("Payment Status",paymentStatus(r.id));
        printField("Instructions","Please show this Rental ID to the counter staff. Payment will be recorded by the administrator. No further action is required here.");
        printTableBorder(new int[]{58},'+','-');
        return true;
    }
    private static void printReturnSummary(Rental r){
        boxTitle("RETURN COMPLETED");
        printField("Rental ID",r.id);printField("Vehicle",r.vehicleModel);printField("Rental Status","RETURNED");
        printField("Payment Status",paymentStatus(r.id));printField("Amount Due",money(r.total));printTableBorder(new int[]{58},'+','-');
    }
    private static void printReturnReceipt(Rental r){
        boxTitle("RETURN RECEIPT");
        System.out.printf("  Rental ID           : %s%n  Customer             : %s%n  Vehicle              : %s%n  Returned At          : %s%n  Rental Status        : RETURNED%n  Payment Status       : %s%n  Amount Due           : %s%n",r.id,r.customerName,r.vehicleModel,r.returnedAt,paymentStatus(r.id),money(r.total));
    }

    // ADMIN FLOW
    private static void adminLogin(){boxTitle("ADMIN LOGIN");String user=readNonEmpty("Username: ");String pass=readNonEmpty("Password: ");if(ADMIN_USER.equals(user)&&ADMIN_PASS.equals(pass)){System.out.println("Login successful.");adminDashboard();}else System.out.println("Invalid username or password.");}
    private static void adminDashboard(){
        while(true){
            // Refresh the dashboard only after the previous feature has completed
            // and the administrator has pressed ENTER to return.
            boxTitle("ADMIN DASHBOARD");
            printDashboardSummary();
            boxTitle("ADMIN MENU");
            printMenu(new String[]{"1. View Vehicle Inventory", "2. Add New Vehicle", "3. Remove Vehicle", "4. Update Vehicle Details", "5. Manage Vehicle Status", "6. Search Vehicles", "7. Rental History", "8. Customer Management", "9. Business Statistics", "10. Vehicle Maintenance", "11. Customer Feedback", "12. Manage Payments", "0. Logout"});
            int n=readInt("Enter your choice: ",0,12);
            if(n==0)return;
            switch(n){
                case 1: viewAllVehicles(); pause("Admin Dashboard"); break;
                case 2: addVehicle(); pause("Admin Dashboard"); break;
                case 3: removeVehicle(); pause("Admin Dashboard"); break;
                case 4: updateVehicle(); break;
                case 5: manageVehicleStatus(); pause("Admin Dashboard"); break;
                case 6: searchVehicles(); pause("Admin Dashboard"); break;
                case 7: rentalHistory(); break;
                case 8: customerManagement(); pause("Admin Dashboard"); break;
                case 9: statistics(); pause("Admin Dashboard"); break;
                case 10: maintenanceMenu(); break;
                case 11: feedbackMenu(); pause("Admin Dashboard"); break;
                case 12: paymentsMenu(); break;
            }
        }
    }

    private static void printDashboardSummary(){
        int total=0,available=0,rented=0,maintenance=0,active=0,returned=0;double revenue=0,pending=0;
        for(Vehicle v:data.vehicles)if(v.active){total++;if(v.status==VehicleStatus.AVAILABLE)available++;else if(v.status==VehicleStatus.RENTED)rented++;else if(v.status==VehicleStatus.UNDER_MAINTENANCE)maintenance++;}
        for(Rental r:data.rentals){if(r.status==RentalStatus.ACTIVE)active++;else{returned++;if(isPaid(r.id))revenue+=r.total;else pending+=r.total;}}
        boxTitle("FLEET & TRANSACTION OVERVIEW");
        System.out.println("FLEET STATUS");
        System.out.printf("  Total Vehicles       : %d%n  Available            : %d%n  Currently Rented     : %d%n  Under Maintenance    : %d%n%n",total,available,rented,maintenance);
        System.out.println("RENTAL STATUS");
        System.out.printf("  Active Rentals       : %d%n  Returned Rentals     : %d%n  Total Bookings       : %d%n%n",active,returned,data.rentals.size());
        System.out.println("FINANCIAL STATUS");
        System.out.printf("  Revenue Collected    : %s%n  Payments Awaiting    : %s%n",money(revenue),money(pending));
        System.out.println("------------------------------------------------------------");
    }

    private static void viewAllVehicles(){boxTitle("VEHICLE INVENTORY");ArrayList<Vehicle> list=new ArrayList<Vehicle>();for(Vehicle v:data.vehicles)if(v.active)list.add(v);displayVehicleTable(list);}
    private static void addVehicle(){
        boxTitle("ADD NEW VEHICLE");System.out.println("1. Car\n2. Bike\n3. Back");int cat=readInt("Select category: ",1,3);if(cat==3)return;
        VehicleCategory category=cat==1?VehicleCategory.CAR:VehicleCategory.BIKE;
        String subtype=chooseSubtype(category,true);if("BACK".equals(subtype))return;
        String model=readNonEmpty("Enter vehicle model/name: ");
        String transmission=chooseTransmission(false);
        Vehicle v;
        if(category==VehicleCategory.CAR){String fuel=chooseFuel(false);int seats=readInt("Seating capacity: ",1,100);double battery="Electric".equalsIgnoreCase(fuel)?readDouble("Battery capacity (kWh): ",0.1,1000):0;double rate=readDouble("Daily rental price (Rs.): ",1,100000000);String id=nextVehicleId("CAR");v=new Car(id,model,subtype,transmission,fuel,seats,rate);v.batteryKWh=battery;}
        else {String fuel=chooseFuel(false);int cc="Electric".equalsIgnoreCase(fuel)?0:readInt("Engine capacity (CC): ",1,10000);double battery="Electric".equalsIgnoreCase(fuel)?readDouble("Battery capacity (kWh): ",0.1,1000):0;double rate=readDouble("Daily rental price (Rs.): ",1,100000000);String id=nextVehicleId("BIKE");v=new Bike(id,model,subtype,transmission,fuel,cc,rate);v.batteryKWh=battery;}
        v.displayDetails();if(askYesNo("Confirm and add this vehicle? (Y/N): ")){data.vehicles.add(v);saveData();messageBox("VEHICLE ADDED","Vehicle added successfully!\nID: "+v.id+"\nIt is now visible to customers.");}else System.out.println("Vehicle addition cancelled.");
    }
    private static void removeVehicle(){
        Vehicle v=selectAdminVehicle("Select vehicle to remove");if(v==null)return;
        if(v.status==VehicleStatus.RENTED||hasActiveRentalForVehicle(v.id)){System.out.println("Cannot remove a vehicle with an active rental.");return;}
        System.out.println("Selected: "+v.id+" - "+v.model);if(askYesNo("Remove from active fleet? Historical rental records will be preserved. (Y/N): ")){v.active=false;v.status=VehicleStatus.REMOVED;saveData();messageBox("VEHICLE REMOVED","Vehicle removed from active fleet. Historical rental records are preserved.");}
    }
    private static void updateVehicle(){
        Vehicle v=selectAdminVehicle("Select vehicle to update");if(v==null)return;
        if (v.status == VehicleStatus.RENTED || hasActiveRentalForVehicle(v.id)) {
            System.out.println("This vehicle has an active rental. Details cannot be modified until it is returned.");
            return;
        }
        while(true){boxTitle("UPDATE VEHICLE DETAILS");v.displayDetails();System.out.println("1. Model Name\n2. Vehicle Type\n3. Transmission\n4. Fuel / Energy Type\n5. Seats / Engine / Battery\n6. Daily Rental Rate\n7. Back");int n=readInt("Choose: ",1,7);if(n==7)return;
            String oldVal,newVal; Runnable apply;
            if(n==1){oldVal=v.model;newVal=readNonEmpty("New model name: ");final String value=newVal;apply=new Runnable(){public void run(){v.model=value;}};}
            else if(n==2){oldVal=v.subtype;String s=chooseSubtype(v.category(),true);if("BACK".equals(s))continue;newVal=s;final String value=newVal;apply=new Runnable(){public void run(){v.subtype=value;}};}
            else if(n==3){oldVal=v.transmission;newVal=chooseTransmission(false);final String value=newVal;apply=new Runnable(){public void run(){v.transmission=value;}};}
            else if(n==4){oldVal=v.fuel;newVal=chooseFuel(false);final String value=newVal;final double battery="Electric".equalsIgnoreCase(value)?readDouble("Battery capacity (kWh): ",0.1,1000):0;apply=new Runnable(){public void run(){v.fuel=value;v.batteryKWh=battery;}};}
            else if(n==5){if(v instanceof Car){oldVal=String.valueOf(((Car)v).seats);newVal=String.valueOf(readInt("New seating capacity: ",1,100));final int value=Integer.parseInt(newVal);final double battery="Electric".equalsIgnoreCase(v.fuel)?readDouble("New battery capacity (kWh): ",0.1,1000):v.batteryKWh;apply=new Runnable(){public void run(){((Car)v).seats=value;v.batteryKWh=battery;}};}else if("Electric".equalsIgnoreCase(v.fuel)){oldVal=String.valueOf(v.batteryKWh)+" kWh";newVal=String.valueOf(readDouble("New battery capacity (kWh): ",0.1,1000))+" kWh";final double value=Double.parseDouble(newVal.replace(" kWh",""));apply=new Runnable(){public void run(){v.batteryKWh=value;}};}else{oldVal=String.valueOf(((Bike)v).engineCC);newVal=String.valueOf(readInt("New engine CC: ",1,10000));final int value=Integer.parseInt(newVal);apply=new Runnable(){public void run(){((Bike)v).engineCC=value;}};}}
            else {oldVal=money(v.dailyRate);final double value=readDouble("New daily rate (Rs.): ",1,100000000);newVal=money(value);apply=new Runnable(){public void run(){v.dailyRate=value;}};}
            System.out.println("Old value: "+oldVal+"\nNew value: "+newVal);if(askYesNo("Save this change? (Y/N): ")){apply.run();saveData();messageBox("VEHICLE UPDATED","Vehicle details updated successfully.");}else messageBox("CANCELLED","Change cancelled. Existing value was retained.");pause("Update Vehicle Details");
        }
    }
    private static void manageVehicleStatus(){Vehicle v=selectAdminVehicle("Select vehicle to manage status");if(v==null)return;System.out.println("Current status: "+v.statusText());if(v.status==VehicleStatus.RENTED||hasActiveRentalForVehicle(v.id)){System.out.println("An active rental controls this vehicle's status. Use the return workflow.");return;}System.out.println("1. Available\n2. Under Maintenance\n3. Unavailable\n4. Back");int n=readInt("Choose status: ",1,4);if(n==4)return;v.status=n==1?VehicleStatus.AVAILABLE:n==2?VehicleStatus.UNDER_MAINTENANCE:VehicleStatus.UNAVAILABLE;saveData();System.out.println("Status updated: "+v.statusText());}
    private static void searchVehicles(){boxTitle("SEARCH VEHICLES");System.out.println("1. By Vehicle ID\n2. By Model Name\n3. By Category\n4. Back");int n=readInt("Choose: ",1,4);if(n==4)return;ArrayList<Vehicle> found=new ArrayList<Vehicle>();if(n==1){String q=readNonEmpty("Vehicle ID: ");Vehicle v=findVehicleById(q);if(v!=null&&v.active)found.add(v);}else if(n==2){String q=readNonEmpty("Model name contains: ").toLowerCase();for(Vehicle v:data.vehicles)if(v.active&&v.model.toLowerCase().contains(q))found.add(v);}else{System.out.println("1. Car\n2. Bike");int c=readInt("Category: ",1,2);for(Vehicle v:data.vehicles)if(v.active&&v.category()==(c==1?VehicleCategory.CAR:VehicleCategory.BIKE))found.add(v);}displayVehicleTable(found);}
    private static Vehicle selectAdminVehicle(String prompt){ArrayList<Vehicle> list=new ArrayList<Vehicle>();for(Vehicle v:data.vehicles)if(v.active)list.add(v);if(list.isEmpty()){System.out.println("No active vehicles in fleet.");return null;}displayVehicleTable(list);String id=readNonEmpty(prompt+" (Vehicle ID): ");Vehicle v=findVehicleById(id);if(v==null||!v.active){System.out.println("Vehicle not found.");return null;}return v;}
    private static void rentalHistory(){
        boxTitle("RENTAL HISTORY");displayRentalTable(data.rentals);
        System.out.println("\n1. View Rental Details by ID\n0. Exit Rental History");
        int n=readInt("Choose: ",0,1);
        if(n==1){Rental r=findRental(readNonEmpty("Rental ID: "));if(r!=null)displayRentalDetails(r);else messageBox("NOT FOUND","Rental ID was not found.");pause("Admin Dashboard");}
    }
    private static void customerManagement(){boxTitle("CUSTOMER MANAGEMENT");if(data.customers.isEmpty()){messageBox("INFORMATION","No customers recorded.");return;}ArrayList<String[]> rows=new ArrayList<String[]>();for(Customer c:data.customers){int count=0;for(Rental r:data.rentals)if(r.customerId.equals(c.id))count++;rows.add(new String[]{c.id,c.name,c.phone,String.valueOf(count)});}printTable(new String[]{"CUSTOMER ID","NAME","PHONE","RENTALS"},rows);String phone=readOptional("Enter customer phone to view history, or press Enter to return: ");if(!phone.isEmpty()){ArrayList<Rental> list=new ArrayList<Rental>();for(Rental r:data.rentals)if(r.phone.equals(phone))list.add(r);displayRentalTable(list);}}
    private static void statistics(){
        boxTitle("BUSINESS STATISTICS");
        int cars=0,bikes=0,available=0,rented=0,maintenance=0,active=0,returned=0;double paid=0,pending=0;
        for(Vehicle v:data.vehicles)if(v.active){if(v.category()==VehicleCategory.CAR)cars++;else bikes++;if(v.status==VehicleStatus.AVAILABLE)available++;if(v.status==VehicleStatus.RENTED)rented++;if(v.status==VehicleStatus.UNDER_MAINTENANCE)maintenance++;}
        for(Rental r:data.rentals){if(r.status==RentalStatus.ACTIVE)active++;else returned++;}
        for(Payment p:data.payments)paid+=p.amount;
        for(Rental r:data.rentals)if(r.status==RentalStatus.RETURNED&&!isPaid(r.id))pending+=r.total;
        double avg=0;if(!data.feedback.isEmpty()){for(Feedback f:data.feedback)avg+=f.rating;avg/=data.feedback.size();}
        String popularVehicle="N/A";int popularCount=0;Map<String,Integer> rentalCounts=new HashMap<String,Integer>();Map<String,Integer> categoryCounts=new HashMap<String,Integer>();
        for(Rental r:data.rentals){Integer count=rentalCounts.get(r.vehicleId);rentalCounts.put(r.vehicleId,count==null?1:count+1);Vehicle v=findVehicleById(r.vehicleId);if(v!=null){String cat=v.category().toString();Integer cc=categoryCounts.get(cat);categoryCounts.put(cat,cc==null?1:cc+1);}}
        for(Map.Entry<String,Integer> e:rentalCounts.entrySet())if(e.getValue()>popularCount){popularCount=e.getValue();Vehicle v=findVehicleById(e.getKey());popularVehicle=v==null?e.getKey():v.model;}
        String popularCategory="N/A";int categoryMax=0;for(Map.Entry<String,Integer> e:categoryCounts.entrySet())if(e.getValue()>categoryMax){categoryMax=e.getValue();popularCategory=e.getKey();}
        System.out.println("FLEET OVERVIEW");
        System.out.printf("  Total Fleet          : %d%n  Cars                 : %d%n  Bikes                : %d%n  Available            : %d%n  Currently Rented     : %d%n  Under Maintenance    : %d%n%n",cars+bikes,cars,bikes,available,rented,maintenance);
        System.out.println("RENTAL OVERVIEW");
        System.out.printf("  Total Transactions   : %d%n  Active Rentals       : %d%n  Completed Rentals    : %d%n  Most Rented Vehicle  : %s%s%n  Popular Category     : %s%n%n",data.rentals.size(),active,returned,popularVehicle,popularCount==0?"":" ("+popularCount+")",popularCategory);
        System.out.println("FINANCIAL OVERVIEW");
        System.out.printf("  Payments Collected   : %s%n  Payments Awaiting    : %s%n  Average Rating       : %s%n",money(paid),money(pending),data.feedback.isEmpty()?"N/A":String.format(Locale.US,"%.2f / 5",avg));
    }

    private static void maintenanceMenu(){
        while(true){
            boxTitle("VEHICLE MAINTENANCE");
            printMenu(new String[]{"1. View Vehicles Under Maintenance","2. Send Vehicle for Maintenance","3. Mark Maintenance Completed","0. Exit Maintenance"});
            int n=readInt("Choose: ",0,3);if(n==0)return;
            if(n==1){ArrayList<Vehicle> list=new ArrayList<Vehicle>();for(Vehicle v:data.vehicles)if(v.active&&v.status==VehicleStatus.UNDER_MAINTENANCE)list.add(v);displayVehicleTable(list);pause("Vehicle Maintenance");}
            else if(n==2){Vehicle v=selectAdminVehicle("Choose vehicle");if(v!=null){if(v.status==VehicleStatus.RENTED)messageBox("ACTION NOT ALLOWED","A rented vehicle must be returned before maintenance.");else if(askYesNo("Send "+v.model+" for maintenance? (Y/N): ")){v.status=VehicleStatus.UNDER_MAINTENANCE;saveData();messageBox("UPDATED","Vehicle marked under maintenance.");}}pause("Vehicle Maintenance");}
            else{Vehicle v=selectAdminVehicle("Choose vehicle");if(v!=null){if(v.status==VehicleStatus.UNDER_MAINTENANCE&&!hasActiveRentalForVehicle(v.id)){if(askYesNo("Mark maintenance completed and make available? (Y/N): ")){v.status=VehicleStatus.AVAILABLE;saveData();messageBox("UPDATED","Vehicle is now available.");}else messageBox("CANCELLED","No changes were made.");}else messageBox("ACTION NOT ALLOWED","Selected vehicle is not under maintenance or has an active rental.");}pause("Vehicle Maintenance");}
        }
    }
    private static void feedbackMenu(){
        boxTitle("CUSTOMER FEEDBACK");
        if(data.feedback.isEmpty()){messageBox("INFORMATION","No feedback has been received yet.");return;}
        double avg=0;ArrayList<String[]> rows=new ArrayList<String[]>();
        for(Feedback f:data.feedback){avg+=f.rating;rows.add(new String[]{f.rentalId,f.customerName,f.vehicleModel,f.rating+"/5",f.comments.isEmpty()?"(No comment)":f.comments});}
        printTable(new String[]{"RENTAL ID","CUSTOMER","VEHICLE","RATING","FEEDBACK"},rows);
        System.out.printf("Average rating: %.2f/5%n",avg/data.feedback.size());
    }
    private static void paymentsMenu(){
        while(true){
            boxTitle("PAYMENTS MANAGEMENT");
            printMenu(new String[]{"1. View Pending Payments", "2. Collect Payment", "3. View Completed Payments", "4. Search Rental Payment", "5. Revenue Summary", "0. Exit Payments"});
            int n=readInt("Enter your choice: ",0,5);
            if(n==0)return;
            if(n==1){showPayments(false);pause("Payments Management");}
            else if(n==2){collectPayment();pause("Payments Management");}
            else if(n==3){showPayments(true);pause("Payments Management");}
            else if(n==4){Rental r=findRental(readNonEmpty("Rental ID: "));if(r==null)messageBox("NOT FOUND","Rental ID was not found.");else paymentDetails(r);pause("Payments Management");}
            else if(n==5){statistics();pause("Payments Management");}
        }
    }

    private static void showPayments(boolean paid){
        boxTitle(paid?"COMPLETED PAYMENTS":"PAYMENTS AWAITING COLLECTION");
        ArrayList<String[]> rows=new ArrayList<String[]>();
        for(Rental r:data.rentals)if((paid&&isPaid(r.id))||(!paid&&r.status==RentalStatus.RETURNED&&!isPaid(r.id)))rows.add(new String[]{r.id,r.customerName,r.vehicleModel,money(r.total),paymentStatus(r.id)});
        if(rows.isEmpty())messageBox("INFORMATION",paid?"No completed payments found.":"No payments are currently awaiting collection.");
        else printTable(new String[]{"RENTAL ID","CUSTOMER","VEHICLE","AMOUNT","STATUS"},rows);
    }

    private static void collectPayment(){ArrayList<Rental> pending=new ArrayList<Rental>();for(Rental r:data.rentals)if(r.status==RentalStatus.RETURNED&&!isPaid(r.id))pending.add(r);if(pending.isEmpty()){System.out.println("There are no pending payments.");return;}displayRentalTable(pending);Rental r=findRental(readNonEmpty("Rental ID to collect payment: "));if(r==null||isPaid(r.id)||r.status!=RentalStatus.RETURNED){System.out.println("Invalid rental, payment already completed, or vehicle has not been returned yet.");return;}paymentDetails(r);System.out.println("\nPayment method:\n1. Cash\n2. UPI\n3. Card");int n=readInt("Select: ",1,3);PaymentMethod method=n==1?PaymentMethod.CASH:n==2?PaymentMethod.UPI:PaymentMethod.CARD;if(askYesNo("Confirm amount received: "+money(r.total)+"? (Y/N): ")){Payment p=new Payment(nextPaymentId(),r.id,r.total,method);data.payments.add(p);saveData();printPaymentReceipt(r,p);}}
    private static void paymentDetails(Rental r){
        boxTitle("PAYMENT DETAILS");printField("Rental ID",r.id);printField("Customer",r.customerName);printField("Vehicle",r.vehicleModel);
        printField("Amount",money(r.total));printField("Payment Status",paymentStatus(r.id));
        for(Payment p:data.payments)if(p.rentalId.equals(r.id)){printField("Payment ID",p.id);printField("Method",p.method);printField("Paid At",p.paidAt);}
        printTableBorder(new int[]{58},'+','-');
    }
    private static void printPaymentReceipt(Rental r,Payment p){
        boxTitle("PAYMENT RECEIPT");printField("Payment ID",p.id);printField("Rental ID",r.id);printField("Customer",r.customerName);printField("Vehicle",r.vehicleModel);
        System.out.println("\nPAYMENT BREAKDOWN");printField("Base Rent",money(r.baseAmount));printField("Tax (5%)",money(r.tax));
        printTableBorder(new int[]{58},'+','-');printField("TOTAL PAID",money(p.amount));printTableBorder(new int[]{58},'+','-');
        printField("Payment Method",p.method);printField("Payment Status","PAID");printField("Paid At",p.paidAt);
        System.out.println("Payment successfully recorded. Thank you!");
    }
    private static void printTable(String[] headers,List<String[]> rows){
        int cols=headers.length;int[] widths=new int[cols];
        for(int c=0;c<cols;c++)widths[c]=headers[c].length();
        for(String[] row:rows)for(int c=0;c<cols;c++)widths[c]=Math.max(widths[c],safeCell(row[c]).length());
        // Header-aware width caps keep tables within roughly 100 terminal columns.
        // Long values wrap into additional lines; they are never truncated.
        for(int c=0;c<cols;c++)widths[c]=Math.min(widths[c],tableColumnCap(headers[c],c));
        printTableBorder(widths,'+','-');
        printTableRow(headers,widths);
        printTableBorder(widths,'+','=');
        for(String[] row:rows)printTableRow(row,widths);
        printTableBorder(widths,'+','-');
    }
    private static int tableColumnCap(String header,int index){
        String h=header==null?"":header.trim().toUpperCase(Locale.ROOT);
        if(h.contains("SPECIFICATION"))return 22;
        if(h.contains("FEEDBACK")||h.contains("COMMENT"))return 24;
        if(h.contains("VEHICLE")||h.equals("MODEL"))return 20;
        if(h.contains("CUSTOMER")&&h.contains("ID"))return 12;
        if(h.equals("CUSTOMER")||h.contains("NAME"))return 16;
        if(h.contains("RENTAL ID")||h.contains("VEHICLE ID")||h.equals("ID"))return 12;
        if(h.contains("CATEGORY"))return 10;
        if(h.contains("TRANSMISSION"))return 12;
        if(h.contains("RATE")||h.contains("AMOUNT")||h.contains("TOTAL"))return 14;
        if(h.contains("PAYMENT"))return 9;
        if(h.contains("STATUS"))return 10;
        if(h.equals("DAYS"))return 5;
        if(h.contains("PHONE"))return 12;
        if(h.contains("RENTALS"))return 8;
        if(h.contains("RATING"))return 7;
        if(h.equals("FEATURE"))return 18;
        return index==0?12:16;
    }
    private static String safeCell(String s){return s==null?"":s.replace("\r"," ").replace("\n"," ");}
    private static List<String> wrapCell(String text,int width){
        String value=safeCell(text);ArrayList<String> out=new ArrayList<String>();
        if(value.isEmpty()){out.add("");return out;}
        while(value.length()>width){int cut=value.lastIndexOf(' ',width);if(cut<=0)cut=width;out.add(value.substring(0,cut));value=value.substring(cut).trim();}
        out.add(value);return out;
    }
    private static void printTableRow(String[] cells,int[] widths){
        List<List<String>> wrapped=new ArrayList<List<String>>();int height=1;
        for(int c=0;c<widths.length;c++){List<String> w=wrapCell(c<cells.length?cells[c]:"",widths[c]);wrapped.add(w);height=Math.max(height,w.size());}
        for(int line=0;line<height;line++){System.out.print('|');for(int c=0;c<widths.length;c++){String value=line<wrapped.get(c).size()?wrapped.get(c).get(line):"";System.out.print(" "+value+repeat(" ",Math.max(0,widths[c]-value.length()))+" |");}System.out.println();}
    }
    private static void printTableBorder(int[] widths,char edge,char fill){System.out.print(edge);for(int w:widths){System.out.print(repeat(String.valueOf(fill),w+2));System.out.print(edge);}System.out.println();}
    private static String repeat(String value,int count){StringBuilder b=new StringBuilder();for(int i=0;i<count;i++)b.append(value);return b.toString();}

    private static void displayVehicleTable(List<Vehicle> list){
        if(list==null||list.isEmpty()){messageBox("INFORMATION","No vehicles found for this selection.");return;}
        ArrayList<String[]> rows=new ArrayList<String[]>();
        for(Vehicle v:list)rows.add(new String[]{v.id,v.model,v.category()==VehicleCategory.CAR?"Car":"Bike",vehicleSpec(v),money(v.dailyRate),v.statusText()});
        printTable(new String[]{"VEHICLE ID","MODEL","CATEGORY","SPECIFICATIONS","RATE / DAY","STATUS"},rows);
    }

    private static String vehicleSpec(Vehicle v) {
        if(v instanceof Car) {
            Car car=(Car)v;
            return car.batteryKWh>0?car.seats+" seats, Electric, "+car.batteryKWh+" kWh":car.seats+" seats, "+car.transmission+", "+car.fuel;
        }
        Bike bike=(Bike)v;
        return bike.engineCC>0?bike.engineCC+" CC, "+bike.transmission+", "+bike.fuel:"Battery "+bike.batteryKWh+" kWh, Electric";
    }
    private static void printVehicleDetails(Vehicle v){
        boxTitle("VEHICLE DETAILS");
        printField("Vehicle ID",v.id);printField("Model",v.model);printField("Category",v.category());
        printField("Type",v.subtype);printField("Transmission",v.transmission);printField("Fuel / Energy",v.fuel);
        printField("Specifications",v.extraDetails());printField("Daily Rental Rate",money(v.dailyRate));printField("Availability",v.statusText());
        printTableBorder(new int[]{58},'+','-');
    }
    private static void printBookingSummary(Rental r){
        boxTitle("BOOKING SUMMARY");
        System.out.println("CUSTOMER DETAILS");
        printField("Name",r.customerName);printField("Phone",r.phone);printField("Email",r.email==null||r.email.isEmpty()?"Not Provided":r.email);
        System.out.println("\nRENTAL DETAILS");
        printField("Vehicle",r.vehicleModel+" ("+r.vehicleId+")");printField("Pickup Date",r.pickupDate);printField("Expected Return",r.expectedReturnDate);
        printField("Duration",r.days+" days");printField("Daily Rate",money(r.dailyRate));
        System.out.println("\nPAYMENT BREAKDOWN");
        printField("Base Rental",money(r.baseAmount));printField("Tax (5%)",money(r.tax));
        printTableBorder(new int[]{58},'+','-');printField("TOTAL AMOUNT",money(r.total));printTableBorder(new int[]{58},'+','-');
        messageBox("PAYMENT INFORMATION","Payment is recorded by the administrator after vehicle return.\nThis demonstration does not process real transactions.");
    }
    private static void printBookingReceipt(Rental r){
        boxTitle("BOOKING CONFIRMED");
        printField("YOUR RENTAL ID",r.id);printTableBorder(new int[]{58},'+','-');
        printField("Customer",r.customerName);printField("Vehicle",r.vehicleModel);printField("Pickup Date",r.pickupDate);
        printField("Expected Return",r.expectedReturnDate);printField("Duration",r.days+" days");printField("Total Amount",money(r.total));
        printField("Rental Status","ACTIVE");printField("Payment Status","PENDING");printTableBorder(new int[]{58},'+','-');
        System.out.println("Keep your Rental ID for booking lookup, return and payment.");
    }
    private static void displayRentalTable(List<Rental> list){
        if(list==null||list.isEmpty()){messageBox("INFORMATION","No rental records found.");return;}
        ArrayList<String[]> rows=new ArrayList<String[]>();
        for(Rental r:list)rows.add(new String[]{r.id,r.customerName,r.vehicleModel,String.valueOf(r.days),money(r.total),paymentStatus(r.id),r.status.toString()});
        printTable(new String[]{"RENTAL ID","CUSTOMER","VEHICLE","DAYS","TOTAL","PAYMENT","STATUS"},rows);
    }

    private static void displayRentalDetails(Rental r){
        boxTitle("RENTAL DETAILS");
        System.out.println("CUSTOMER");
        printField("Name",r.customerName);printField("Phone",r.phone);printField("Email",r.email==null||r.email.isEmpty()?"Not Provided":r.email);
        System.out.println("\nRENTAL");
        printField("Rental ID",r.id);printField("Vehicle",r.vehicleModel+" ("+r.vehicleId+")");printField("Pickup Date",r.pickupDate);
        printField("Expected Return",r.expectedReturnDate);printField("Duration",r.days+" days");printField("Daily Rate",money(r.dailyRate));
        System.out.println("\nPAYMENT BREAKDOWN");
        printField("Base Rent",money(r.baseAmount));printField("Tax (5%)",money(r.tax));printField("Total",money(r.total));
        printField("Rental Status",r.status);printField("Payment Status",paymentStatus(r.id));printField("Booked At",r.bookedAt);
        if(r.returnedAt!=null)printField("Returned At",r.returnedAt);
        printTableBorder(new int[]{58},'+','-');
    }
    private static String nextCustomerId(){String id;do{id="CUST"+data.customerCounter++;}while(customerIdExists(id));return id;}
    private static boolean customerIdExists(String id){for(Customer c:data.customers)if(c.id.equalsIgnoreCase(id))return true;return false;}
    private static String nextRentalId(){String id;do{id="RENT"+data.rentalCounter++;}while(findRental(id)!=null);return id;}
    private static String nextPaymentId(){String id;do{id="PAY"+data.paymentCounter++;}while(paymentIdExists(id));return id;}
    private static boolean paymentIdExists(String id){for(Payment p:data.payments)if(p.id.equalsIgnoreCase(id))return true;return false;}
    private static boolean hasActiveRentalForVehicle(String vehicleId){for(Rental r:data.rentals)if(r.vehicleId.equalsIgnoreCase(vehicleId)&&r.status==RentalStatus.ACTIVE)return true;return false;}
    private static String nextVehicleId(String prefix){int counter=prefix.equals("CAR")?data.vehicleCounter:data.bikeCounter;String candidate;do{candidate=prefix+counter++;}while(findVehicleById(candidate)!=null);if(prefix.equals("CAR"))data.vehicleCounter=counter;else data.bikeCounter=counter;return candidate;}
    private static Vehicle findVehicleById(String id){for(Vehicle v:data.vehicles)if(v.id.equalsIgnoreCase(id))return v;return null;}
    private static Rental findRental(String id){for(Rental r:data.rentals)if(r.id.equalsIgnoreCase(id))return r;return null;}
    private static Customer findCustomerByPhone(String phone){for(Customer c:data.customers)if(c.phone.equals(phone))return c;return null;}
    private static boolean hasFeedback(String rentalId){for(Feedback f:data.feedback)if(f.rentalId.equals(rentalId))return true;return false;}
    private static boolean isPaid(String rentalId){for(Payment p:data.payments)if(p.rentalId.equals(rentalId))return true;return false;}
    private static String paymentStatus(String rentalId){return isPaid(rentalId)?"PAID":"PENDING";}
    private static double roundMoney(double amount){return Math.round(amount*100.0)/100.0;}
    private static String money(double amount){return "INR "+new java.text.DecimalFormat("#,##,##0.00",java.text.DecimalFormatSymbols.getInstance(Locale.US)).format(roundMoney(amount));}
    private static String now(){return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());}
    private static String truncate(String s,int max){if(s==null)return "";return s.length()>max?s.substring(0,max-1)+"...":s;}
    private static void boxTitle(String title){
        String clean=title==null?"":title;
        int width=Math.max(62,clean.length()+6);
        System.out.println("\n+"+repeat("-",width-2)+"+");
        System.out.println("|"+centerText(clean,width-2)+"|");
        System.out.println("+"+repeat("-",width-2)+"+");
    }
    private static String centerText(String text,int width){
        if(text.length()>=width)return text;
        int left=(width-text.length())/2;return repeat(" ",left)+text+repeat(" ",width-text.length()-left);
    }
    private static void printMenu(String[] lines){
        int width=62;System.out.println("+"+repeat("-",width-2)+"+");
        for(String line:lines){String v=line.length()>width-4?line.substring(0,width-7)+"...":line;System.out.printf("| %-"+(width-4)+"s |%n",v);}
        System.out.println("+"+repeat("-",width-2)+"+");
    }
    private static void printField(String label,Object value){
        final int boxWidth=62,labelWidth=20,valueWidth=boxWidth-4-labelWidth-3;
        String key=label==null?"":label;String val=value==null?"":String.valueOf(value);
        List<String> lines=wrapCell(val,valueWidth);
        System.out.printf("  %-"+labelWidth+"s : %s%n",key,lines.get(0));
        for(int i=1;i<lines.size();i++)System.out.printf("  %-"+labelWidth+"s   %s%n","",lines.get(i));
    }
    private static void messageBox(String heading,String message){
        int width=62;System.out.println("\n+"+repeat("-",width-2)+"+");
        String h=heading==null?"":heading;System.out.printf("| %-"+(width-4)+"s |%n",truncate(h,width-4));
        System.out.println("+"+repeat("-",width-2)+"+");
        for(String line:message.split("\\n")){for(String part:wrapCell(line,width-4))System.out.printf("| %-"+(width-4)+"s |%n",part);}
        System.out.println("+"+repeat("-",width-2)+"+");
    }
    private static void pause(String destination){System.out.print("\nPress ENTER to return to "+destination+"...");SC.nextLine();}

    private static String readRentalDate(String prompt) {
        SimpleDateFormat format = new SimpleDateFormat("dd-MM-yyyy"); format.setLenient(false);
        Calendar today = Calendar.getInstance(); today.set(Calendar.HOUR_OF_DAY,0); today.set(Calendar.MINUTE,0); today.set(Calendar.SECOND,0); today.set(Calendar.MILLISECOND,0);
        while (true) {
            String input = readNonEmpty(prompt);
            try {
                if(!input.matches("\\d{2}-\\d{2}-\\d{4}"))throw new java.text.ParseException("Invalid date format",0);
                java.text.ParsePosition pos=new java.text.ParsePosition(0);Date parsed=format.parse(input,pos);
                if(parsed==null||pos.getIndex()!=input.length())throw new java.text.ParseException("Invalid date",pos.getErrorIndex());
                if(parsed.before(today.getTime())) { System.out.println("Rental date cannot be in the past."); continue; }
                return format.format(parsed);
            } catch (java.text.ParseException e) { System.out.println("Enter a valid date in DD-MM-YYYY format."); }
        }
    }
    private static String calculateReturnDate(String start, int days) {
        try { SimpleDateFormat format = new SimpleDateFormat("dd-MM-yyyy"); format.setLenient(false); Calendar c=Calendar.getInstance(); c.setTime(format.parse(start)); c.add(Calendar.DAY_OF_MONTH,days); return format.format(c.getTime()); }
        catch (Exception e) { return start; }
    }
    private static int readInt(String prompt,int min,int max){while(true){System.out.print(prompt);String s=SC.nextLine().trim();try{int n=Integer.parseInt(s);if(n<min||n>max){System.out.println("Please enter a number between "+min+" and "+max+".");continue;}return n;}catch(NumberFormatException e){System.out.println("Invalid input. Enter a whole number.");}}}
    private static int readInt(String prompt){while(true){System.out.print(prompt);String s=SC.nextLine().trim();try{int n=Integer.parseInt(s);if(n<0){System.out.println("Enter zero or a positive number.");continue;}return n;}catch(NumberFormatException e){System.out.println("Invalid input. Enter a whole number.");}}}
    private static double readDouble(String prompt,double min,double max){while(true){System.out.print(prompt);String s=SC.nextLine().trim();try{String normalized=s.replace(",","").replaceAll("(?i)^rs\\.?\\s*","").trim();double d=Double.parseDouble(normalized);if(Double.isNaN(d)||Double.isInfinite(d)||d<min||d>max){System.out.println("Enter a valid amount between "+min+" and "+max+".");continue;}return d;}catch(NumberFormatException e){System.out.println("Invalid amount. Enter one numeric amount (example: 6000), not a range.");}}}
    private static String readNonEmpty(String prompt){while(true){System.out.print(prompt);String s=SC.nextLine().trim();if(!s.isEmpty())return s;System.out.println("This field cannot be empty.");}}
    private static String readOptional(String prompt){System.out.print(prompt);return SC.nextLine().trim();}
    private static String readEmailOptional(String prompt){while(true){String email=readOptional(prompt);if(email.isEmpty()||email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"))return email;System.out.println("Enter a valid email or leave blank.");}}
    private static String readPhone(String prompt){while(true){System.out.print(prompt);String p=SC.nextLine().trim();if(p.matches("[0-9]{10}"))return p;System.out.println("Please enter exactly 10 digits.");}}
    private static boolean askYesNo(String prompt){while(true){System.out.print(prompt);String s=SC.nextLine().trim().toUpperCase();if(s.equals("Y")||s.equals("YES"))return true;if(s.equals("N")||s.equals("NO"))return false;System.out.println("Please enter Y or N.");}}

}

