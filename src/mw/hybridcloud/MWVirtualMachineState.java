package mw.hybridcloud;
import java.util.HashMap;
import java.util.Map;

/* An enum to specify the state of a VM instance for both AWS and OSC.
   Since the terminology is not the same, we need to map from the AWS/OSC terminology to this one.
 
*/

enum MWVirtualMachineState {
    BUILDING("building"),
    RUNNING("running"),
    STOPPING("stopping"),
    STOPPED("stopped"),
    TERMINATING("terminating"),
    TERMINATED("terminated"),
    UNKNOWN("unknown");

    String value;
    MWVirtualMachineState(String val) {
        value = val;
    }

    String getStringValue(){
        return value;
    }

    private static final Map<String, MWVirtualMachineState> mapAWS = new HashMap<>(values().length, 1);
    private static final Map<String, MWVirtualMachineState> mapOSC = new HashMap<>(values().length, 1);
    static {
        //Create Map for AWS state names to MWVMState names
        String keyAWS;
        for (MWVirtualMachineState state : values()){
            switch(state.value){
                case "building":
                   keyAWS = "pending";
                   break;
                case "terminating":
                    keyAWS = "shutting-down";
                    break;
                default:
                    keyAWS = state.value;
            }
            mapAWS.put(keyAWS, state);
        }
        //Create Map for OSC state names to MWVMState names
        //TODO: Complete with possible OSC returns
        String keyOSC;
        for (MWVirtualMachineState state : values()){
            switch(state.value){
                case "running":
                    keyOSC = "active";
                    break;
                case "terminated":
                    keyOSC = "deleted";
                    break;
                default:
                    keyOSC = state.value;

            }
            mapOSC.put(keyOSC, state);
        }

    }

    //Create MWVMState by specifying string value of state as returned by AWS API
    public static MWVirtualMachineState getStateAWS(String name) {
        MWVirtualMachineState state = mapAWS.get(name);
        if (state == null) {
            throw new IllegalArgumentException("Invalid category name: " + name);
        }
        return state;
    }

    //Create MWVMState by specifying string value of state as returned by OSC API
    public static MWVirtualMachineState getStateOSC(String name) {
        MWVirtualMachineState state = mapOSC.get(name);
        if (state == null) {
            throw new IllegalArgumentException("Invalid category name: " + name);
        }
        return state;
    }

    }