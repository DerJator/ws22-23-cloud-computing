JC = javac
CLASSPATH = out:$(shell printf %s: lib/*.jar)
JCFLAGS = -d ./out/ -sourcepath ./src/ -cp $(CLASSPATH)

DIR_SRC := ./src
DIR_OUT := ./out



TARGET_MWRegistryClient := $(DIR_OUT)/mw/client/MWRegistryClient.class

.PHONY: all run-registry-client

all: $(TARGET_MWRegistryClient) run-registry-client

run-registry-client:
	java -cp $(CLASSPATH) mw.client.MWRegistryClient


$(TARGET_MWRegistryClient): $(DIR_SRC)/mw/client/MWRegistryClient.java
	$(JC) $(JCFLAGS) $<


.PHONY: clean
clean:
	-rm -r $(DIR_OUT)
