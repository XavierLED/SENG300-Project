# CampusPlan Student Project

# Installation Instructions

Prequisites:

1. You must have [Java 21](https://www.oracle.com/java/technologies/javase/jdk21-archive-downloads.html) installed either from oracle or openJDK. 

2. You need to have the latest version of [Maven](https://maven.apache.org/) installed.

3. That's it!

Run the following set of commands after cloning the repository:

    1. Enter the project directory with `cd ./final-project/`

    2. Validate the maven project with `mvn validate`. If any issues occur follow the instruction provided in the terminal 

## Build

To build the project simply run `mvn package` within `./final-project/`.
Make sure to save the project jar file path.

## Test

To test the the project run `mvn test`.

To copy the report over run the following command `cp -r ./target/surefire-reports/* ../docs/test-report/`

## Run

Make sure to run the build instructions before hand.

To run the jar function: `java -jar <path to jar file>`

# Dataset

## How to seed the dataset

## How to reset the backup

# Known Limitations

# Component Layout