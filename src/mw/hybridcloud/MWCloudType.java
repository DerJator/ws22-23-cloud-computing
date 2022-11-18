package mw.hybridcloud;

enum MWCloudType {
    AWS("aws"), OSC("osc");

    String value;

    MWCloudType(String val) {
        value = val;
    }

}
