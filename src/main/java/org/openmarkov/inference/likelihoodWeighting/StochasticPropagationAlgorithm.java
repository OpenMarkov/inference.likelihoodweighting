/*
 * Copyright (c) CISIAD, UNED, Spain,  2018. Licensed under the GPLv3 licence
 * Unless required by applicable law or agreed to in writing,
 * this code is distributed on an "AS IS" basis,
 * WITHOUT WARRANTIES OF ANY KIND.
 */
package org.openmarkov.inference.likelihoodWeighting;

import org.openmarkov.core.exception.*;
import org.openmarkov.core.inference.InferenceAlgorithm;
import org.openmarkov.core.inference.annotation.InferenceAnnotation;
import org.openmarkov.core.inference.tasks.Propagation;
import org.openmarkov.core.model.graph.Link;
import org.openmarkov.core.model.network.EvidenceCase;
import org.openmarkov.core.model.network.Finding;
import org.openmarkov.core.model.network.Node;
import org.openmarkov.core.model.network.NodeType;
import org.openmarkov.core.model.network.ProbNet;
import org.openmarkov.core.model.network.ProbNetOperations;
import org.openmarkov.core.model.network.Variable;
import org.openmarkov.core.model.network.constraint.PNConstraint;
import org.openmarkov.core.model.network.modelUncertainty.XORShiftRandom;
import org.openmarkov.core.model.network.potential.Potential;
import org.openmarkov.core.model.network.potential.PotentialRole;
import org.openmarkov.core.model.network.potential.StrategyTree;
import org.openmarkov.core.model.network.potential.TablePotential;
import org.openmarkov.core.model.network.potential.operation.DiscretePotentialOperations;
import org.openmarkov.core.model.network.type.BayesianNetworkType;
import org.openmarkov.core.model.network.type.NetworkType;
import org.openmarkov.core.model.network.type.TuningNetworkType;
import sun.reflect.generics.reflectiveObjects.NotImplementedException;

import java.util.*;

/**
 * Father of likelihood wieghting and logic sampling for bayesian networks. It reunites its many similarities.
 *
 * @author ibermejo
 * @author fjdiez
 * @author iagoparis
 * @version 1.0
 */

public abstract class StochasticPropagationAlgorithm extends InferenceAlgorithm implements Propagation {

    // ATTRIBUTES

    public String name = "undefinedStochasticPropagationAlgorithm"; // Default name. Should not get to the final algorithm
    public String netName = "anyNetYet";

    private static final int DEFAULT_SAMPLE_SIZE = 10000; // Default sample size
    private int sampleSize = DEFAULT_SAMPLE_SIZE;
    public Stopwatch stopwatch = new Stopwatch();
    private double algorithmExecutionTime = 0;

    private List<Variable> variablesToSample;

    /**
     * Should the algorithm store samples (e. g. for printing purposes).
     */
    private boolean storeSamples = false;
    private double[][] sampleStorage;
    private HashMap<Variable, TablePotential> potentialsStorage;

    /**
     * Sum of every weight computed
     */
    private double accumulatedWeight;

    /**
     * Number of samples in which the weight is non-null
     */
    private int positiveSampleCount;

    private EvidenceCase postResolutionEvidence;



    // CONSTRUCTOR

    public StochasticPropagationAlgorithm(ProbNet probNet) throws NotEvaluableNetworkException {
        super(probNet);
        netName = probNet.getName();
        postResolutionEvidence = new EvidenceCase();
    }



    // GETTERS AND SETTERS

    public String getNetName() {
        return netName;
    }

    /**
     * @param sampleSize the sampleSize to set
     */
    public void setSampleSize(int sampleSize) {
        this.sampleSize = sampleSize;
    }

    /**
     * @return the sampleSize
     */
    public int getSampleSize() {
        return sampleSize;
    }

    public double getAlgorithmExecutionTime() {
        return algorithmExecutionTime;
    }

    public List<Variable> getVariablesToSample() {
        return variablesToSample;
    }
    public void setVariablesToSample(List<Variable> variablesToSample) {
        this.variablesToSample = variablesToSample;
    }

    @Override
    public void setVariablesOfInterest(List<Variable> variablesOfInterest) {

    }


    // Storage getters and setters
    public boolean isStoreSamples() {
        return storeSamples;
    }
    public void setStoreSamples(boolean storeSamples) {
        this.storeSamples = storeSamples;
    }

    public double[][] getSampleStorage() {
        return sampleStorage;
    }
    public void setSampleStorage(double[][] sampleStorage) {
        this.sampleStorage = sampleStorage;
    }

    public HashMap<Variable, TablePotential> getPotentialsStorage() {
        return potentialsStorage;
    }
    public void setPotentialsStorage(HashMap<Variable, TablePotential> potentialsStorage) {
        this.potentialsStorage = potentialsStorage;
    }


    public int getPositiveSampleCount() {
        return positiveSampleCount;
    }
    public void setPositiveSampleCount(int positiveSampleCount) {
        this.positiveSampleCount = positiveSampleCount;
    }

    /**
     * Returns the accumulatedWeight.
     *
     * @return the accumulatedWeight.
     */
    public double getAccumulatedWeight() {
        return accumulatedWeight;
    }
    public void setAccumulatedWeight(double accumulatedWeight) {
        this.accumulatedWeight = accumulatedWeight;
    }


    public double getPositiveSampleRatio() {
        return positiveSampleCount / (double) sampleSize;
    }



    public EvidenceCase getPostResolutionEvidence() {
        return postResolutionEvidence;
    }
    @Override
    public void setPostResolutionEvidence(EvidenceCase postResolutionEvidence) {
        this.postResolutionEvidence = postResolutionEvidence;
    }


    @Override
    protected List<NetworkType> getPossibleNetworkTypes() {
        List<NetworkType> possibleNetworkTypes = new ArrayList<>();
        possibleNetworkTypes.add(BayesianNetworkType.getUniqueInstance());
        //possibleNetworkTypes.add(InfluenceDiagramType.getUniqueInstance());
        return possibleNetworkTypes;
    }

    @Override
    protected List<PNConstraint> getAdditionalConstraints() {
        /// TODO check that the network has no decision nodes
		/*
		if (probNet.getNetworkType().equals(TuningNetworkType.getUniqueInstance())) {
			setEvidenceInDecisionNodes(probNet, evidence);
		}*/
        return new ArrayList<>();
    }


    // Utilities getters. Not implemented for bayesian networks.
    public TablePotential getGlobalUtility() throws IncompatibleEvidenceException {
        return null;
    }
    public Potential getOptimizedPolicy(Variable decisionVariable)
            throws IncompatibleEvidenceException, UnexpectedInferenceException {
        return null;
    }

    public Potential getExpectedUtilities(Variable decisionVariable)
            throws IncompatibleEvidenceException, UnexpectedInferenceException {
        return null;
    }

    public StrategyTree getOptimalStrategy()
            throws IncompatibleEvidenceException, UnexpectedInferenceException {
        // TODO Auto-generated method stub
        return null;
    }
    // END OF GETTERS AND SETTERS

    /**
     * Calls the next constructor with the default variables of interest of the net
     *
     * @return a HashMap with a potential asociated to each variable
     * @throws IncompatibleEvidenceException
     * @throws UnexpectedInferenceException
     * @throws NotEvaluableNetworkException
     */
    @Override
    public HashMap<Variable, TablePotential> getPosteriorValues() throws IncompatibleEvidenceException,
            UnexpectedInferenceException, NotEvaluableNetworkException {
        List<Variable> variablesOfInterest = probNet.getVariables();
        return getPosteriorValues(variablesOfInterest);
    }


    /**
     * Propagates the evidence through the net using a stochastic propagation algorithm
     *
     * @return a HashMap with a potential asociated to each variable
     * @throws IncompatibleEvidenceException
     * @throws UnexpectedInferenceException
     * @throws NotEvaluableNetworkException
     */
    public HashMap<Variable, TablePotential> getPosteriorValues(List<Variable> variablesOfInterest)
            throws IncompatibleEvidenceException, UnexpectedInferenceException,
                   NotEvaluableNetworkException {

        // Begin the time measure
        stopwatch.on();

        EvidenceCase evidence = getPostResolutionEvidence();
        evidence.fuse(getPreResolutionEvidence(), true);

        HashMap<Variable, TablePotential> posteriorValues;
        posteriorValues = new HashMap<>();


        /// TODO Are link restrictions necessary?
        List<Potential> linkRestrictions = buildLinkRestrictionList(probNet);

        variablesToSample = getVariablesToSample(variablesOfInterest, evidence);

        // Order variables to sample ancestrally
        variablesToSample = ProbNetOperations.sortTopologically(probNet, variablesToSample);




        /// Potential of variables to sample
        ArrayList<Potential> potentialsToSample = new ArrayList<Potential>();


        for (Variable variable : variablesToSample) {
            /// Precondition: getPotentials must return TablePotentials for the sample method to execute properly.
            /// I don't know how.
            potentialsToSample.addAll(probNet.getNode(variable).getPotentials());
        }


        // [Iñigo] Apply penalty for utility nodes without observed parents. Cochlear-specific.
        // TODO [Iñigo] Remove this Hack ASAP
		/*
		if (probNet.additionalProperties.containsKey("unobservedUtilityPenalty")) {
			// Parse from string to int the penalty
			int utilityPenalty = Integer
					.parseInt(probNet.additionalProperties.get("unobservedUtilityPenalty").toString());

			// Goes through the potentials.
			for (int i = 0; i < potentialsToSample.size(); i++) {
				Potential potential = potentialsToSample.get(i);

				// Two ifs one before the other. Why not merge them with one common condition?
				// If the condition gets very long. Declare boolean variables to simplify it.

				// If the role of the potential is UTILITY (it is an enum)
				// and the potential has not an evidence
				// and is of type TablePotential
				if (potential.getPotentialRole() == PotentialRole.UTILITY && !evidence //UTILITY is commented. Why?
						.existsEvidence(potential.getVariables())) {

					if (potential instanceof TablePotential) {

						// Why cast if you tested type just before? Maybe copy does not return a TablePotential?
						TablePotential potentialCopy = (TablePotential) potential.copy();
						double[] values = potentialCopy.values;

						// Divide the values of the potential by the penalty
						// Utility penalties are not additive?
						for (int j = 0; j < values.length; j++) {
							values[j] /= utilityPenalty;
						}

						// Set the corrected potentials
						potentialsToSample.set(i, potentialCopy);
					}
				}
			}
		}*/


        ArrayList<double[]> accumulatedProbabilities = sampleAndWeigh(variablesOfInterest, evidence,
                                                                    potentialsToSample, linkRestrictions, storeSamples);



        for (int i = 0; i < variablesOfInterest.size(); i++) {
            double[] accumulatedValues = accumulatedProbabilities.get(i);
            if (accumulatedValues.length > 1) {
                // normalize
                double sum = 0;
                for (int j = 0; j < accumulatedValues.length; j++) {
                    sum += accumulatedValues[j];
                }
                for (int j = 0; j < accumulatedValues.length; j++) {
                    accumulatedValues[j] = accumulatedValues[j] / sum;
                }

            } else {  // it is a numeric variable
                accumulatedValues[i] = accumulatedValues[i] / accumulatedWeight;
            }

            TablePotential sampledProbabilities = new TablePotential(PotentialRole.JOINT_PROBABILITY,
                    variablesOfInterest.get(i));
            sampledProbabilities.values = accumulatedValues;


            posteriorValues
                    .put(variablesOfInterest.get(i), sampledProbabilities);
        }

        // stop the time measure
        algorithmExecutionTime = stopwatch.off();

        if (storeSamples) {
            setPotentialsStorage(posteriorValues);
        }

        return posteriorValues;

    } // End of getPosteriorValues


    // Abstract methods that each child polymorphs
    protected abstract ArrayList<double[]> sampleAndWeigh(List<Variable> variablesOfInterest, EvidenceCase evidence,
                                                          List<Potential> potentialsToSample, List<Potential> linkRestrictions,
                                                          boolean storeSamples)
                                                    throws IncompatibleEvidenceException;

    protected abstract List<Variable> getVariablesToSample(List<Variable> variablesOfInterest, EvidenceCase evidence);



    // OTHER METHODS USED

    private int getSampleIndex(List<Variable> variables, int[] offsets,
                               HashMap<Variable, Integer> sampledStateIndexes) {
        int position = 0;
        for (int i = 0; i < variables.size(); i++) {
            Variable variable = variables.get(i);
            int indexVariable = variables.indexOf(variable);
            if (indexVariable != -1) {
                position += offsets[indexVariable] * sampledStateIndexes.get(variable);
            }
        }
        return position;
    }


    // For tuning nets
    private void setEvidenceInDecisionNodes(ProbNet probNet, EvidenceCase evidence)
            throws IncompatibleEvidenceException {

        for (Variable variable : probNet.getVariables(NodeType.DECISION)) {
            if (!evidence.contains(variable)) {
                try {
                    evidence.addFinding(new Finding(variable, 1));
                } catch (InvalidStateException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    private List<Potential> buildLinkRestrictionList(ProbNet probNet) {
        List<Potential> linkRestrictions = new ArrayList<>();
        for (Link<Node> link : probNet.getLinks()) {
            if (link.hasRestrictions()) {
                linkRestrictions.add(link.getRestrictionsPotential());
            }
        }
        return linkRestrictions;
    }

    // METHODS NOT USED

    // Only in test
    public Map<Variable, TablePotential> getFamilyJointProbabilities() throws IncompatibleEvidenceException {

        Map<Variable, TablePotential> jointProbabilities = new HashMap<>();
        probNet = probNet;
        EvidenceCase evidence = getPostResolutionEvidence();
        evidence.fuse(getPreResolutionEvidence(), true);

        // Tuning Networks: Set evidence in all decision nodes
        if (probNet.getNetworkType().equals(TuningNetworkType.getUniqueInstance())) {
            setEvidenceInDecisionNodes(probNet, evidence);
        }

        // Build link restrictions list
        List<Potential> linkRestrictions = buildLinkRestrictionList(probNet);

        // List of variables to sample
        List<Variable> variablesToSample = getVariablesToSample(probNet.getVariables(NodeType.CHANCE), evidence);

        // Order variables to sample ancestrally
        variablesToSample = ProbNetOperations.sortTopologically(probNet, variablesToSample);

        List<Potential> potentialsToSample = new ArrayList<Potential>();
        for (Variable variable : variablesToSample) {
            potentialsToSample.addAll(probNet.getNode(variable).getPotentials());
        }

        // List of Variables of Evidence
        List<Variable> variablesOfEvidence = evidence.getVariables();
        List<Potential> potentialsOfEvidence = new ArrayList<Potential>();
        for (Variable variable : variablesOfEvidence) {
            try {
                potentialsOfEvidence.addAll(probNet.getNode(variable).getPotentials());
            } catch (NullPointerException e) {
                throw new NullPointerException("Variable " + variable.getName() + " has no Potential");
            }
        }
/*
		List<int[]> parentIndexes = new ArrayList<int[]>();
		for (Potential potential : potentialsOfEvidence) {
			int[] indexes = new int[potential.getVariables().size() - 1];
			for (int j = 1; j < potential.getVariables().size(); j++) {
				indexes[j - 1] = variablesToSample.indexOf(potential.getVariable(j));
			}
			parentIndexes.add(indexes);
		}*/

        HashMap<Variable, Integer> sampledStateIndexes = new HashMap<Variable, Integer>();
        for (Variable variable : evidence.getVariables()) {
            sampledStateIndexes.put(variable, evidence.getFinding(variable).getStateIndex());
        }

        Map<Potential, int[]> potentialOffsets = new HashMap<>();
        for (Potential potential : potentialsToSample) {
            TablePotential accruedProbability = new TablePotential(potential.getVariables(),
                    PotentialRole.JOINT_PROBABILITY);
            for (int i = 0; i < accruedProbability.values.length; i++) {
                accruedProbability.values[i] = 0.0;
            }
            jointProbabilities.put(potential.getVariable(0), accruedProbability);
            int[] dimensions = TablePotential.calculateDimensions(potential.getVariables());
            int[] offsets = TablePotential.calculateOffsets(dimensions);

            potentialOffsets.put(potential, offsets);
        }

        // Loop through sampling until we reach sample limit
        accumulatedWeight = 0.0;
        positiveSampleCount = 0;
        Random randomGenerator = new Random();

        for (int i = 0; i < sampleSize; i++) {
            // Sample
            for (Potential potential : potentialsToSample) {
                sampledStateIndexes
                        .put(potential.getVariable(0), potential.sampleConditionedVariable(randomGenerator, sampledStateIndexes));
            }
            // Weight sample according to likelihood
            double weight = 1.0;
            for (Potential potential : potentialsOfEvidence) {
                // Ignore potentials that belong to parentless nodes as they are constant across samples
                if (potential.getVariables().size() > 1 || potential.getProbability(sampledStateIndexes) == 0) {
                    weight *= potential.getProbability(sampledStateIndexes);
                }
            }
            for (Potential potential : linkRestrictions) {
                weight *= potential.getProbability(sampledStateIndexes);
            }

            for (Potential potential : potentialsToSample) {
                List<Variable> variables = potential.getVariables();
                int[] offsets = potentialOffsets.get(potential);
                jointProbabilities.get(potential.getVariable(0)).values[getSampleIndex(variables, offsets,
                        sampledStateIndexes)] += weight;
            }
            accumulatedWeight += weight;
            if (weight > 0)
                positiveSampleCount++;
        }
        // Construct list of evidence potentials
        Map<Variable, TablePotential> evidencePotentials = new HashMap<>();
        for (Finding finding : evidence.getFindings()) {
            Variable evidenceVariable = finding.getVariable();
            TablePotential evidencePotential = new TablePotential(PotentialRole.JOINT_PROBABILITY, evidenceVariable);

            for (int i = 0; i < evidenceVariable.getNumStates(); i++) {
                evidencePotential.values[i] = (finding.getStateIndex() == i) ? 1.0 : 0.0;
            }
            evidencePotentials.put(evidenceVariable, evidencePotential);
        }

        for (Potential potential : potentialsOfEvidence) {
            ArrayList<TablePotential> evidencePotentialList = new ArrayList<>();
            evidencePotentialList.add((TablePotential) potential);
            for (Variable evidenceVariable : potential.getVariables()) {
                if (evidencePotentials.containsKey(evidenceVariable)) {
                    evidencePotentialList.add(evidencePotentials.get(evidenceVariable));
                }
            }
            TablePotential evidencePotential = DiscretePotentialOperations.multiply(evidencePotentialList);
            jointProbabilities.put(potential.getVariable(0), evidencePotential);
        }

        try {
            // Normalize
            for (TablePotential jointProbability : jointProbabilities.values()) {
                jointProbability.setPotentialRole(PotentialRole.JOINT_PROBABILITY);
                DiscretePotentialOperations.normalize(jointProbability);
            }
        } catch (NormalizeNullVectorException e) {
            throw new IncompatibleEvidenceException(e.getMessage());
        }

        return jointProbabilities;
    }

    public TablePotential getJointProbability(List<Variable> variables) throws IncompatibleEvidenceException, NoSuchMethodException {

        int[] dimensions = TablePotential.calculateDimensions(variables);
        int[] offsets = TablePotential.calculateOffsets(dimensions);

        EvidenceCase evidence = getPostResolutionEvidence();
        evidence.fuse(getPreResolutionEvidence(), true);

        // Tuning Networks: Set evidence in all decision nodes
        if (probNet.getNetworkType().equals(TuningNetworkType.getUniqueInstance())) {
            setEvidenceInDecisionNodes(probNet, evidence);
        }

        // Build link restrictions list
        List<Potential> linkRestrictions = buildLinkRestrictionList(probNet);

        // List of variables to sample
        List<Variable> variablesToSample = getVariablesToSample(probNet.getVariables(NodeType.CHANCE), evidence);

        variablesToSample = ProbNetOperations.sortTopologically(probNet, variablesToSample);

        List<Potential> potentialsToSample = new ArrayList<Potential>();
        for (Variable variable : variablesToSample) {
            potentialsToSample.addAll(probNet.getNode(variable).getPotentials());
        }

        // List of Variables of Evidence
        List<Variable> variablesOfEvidence = evidence.getVariables();
        List<Potential> potentialsOfEvidence = new ArrayList<Potential>();
        for (Variable variable : variablesOfEvidence) {
            try {
                potentialsOfEvidence.addAll(probNet.getNode(variable).getPotentials());
            } catch (NullPointerException e) {
                throw new NullPointerException("Variable " + variable.getName() + " has no Potential");
            }
        }

/*		List<int[]> parentIndexes = new ArrayList<int[]>();
		for (Potential potential : potentialsOfEvidence) {
			int[] indexes = new int[potential.getVariables().size() - 1];
			for (int j = 1; j < potential.getVariables().size(); j++) {
				indexes[j - 1] = variablesToSample.indexOf(potential.getVariable(j));
			}
			parentIndexes.add(indexes);
		}*/

        HashMap<Variable, Integer> sampledStateIndexes = new HashMap<Variable, Integer>();
        for (Variable variable : evidence.getVariables()) {
            sampledStateIndexes.put(variable, evidence.getFinding(variable).getStateIndex());
        }

        TablePotential jointProbability = new TablePotential(variables, PotentialRole.JOINT_PROBABILITY);
        accumulatedWeight = 0.0;
        positiveSampleCount = 0;

        // Loop through sampling until we reach sample limit
        Random randomGenerator = new Random();
        for (int i = 0; i < sampleSize; i++) {
            // Sample
            for (Potential potential : potentialsToSample) {
                sampledStateIndexes
                        .put(potential.getVariable(0), potential.sampleConditionedVariable(randomGenerator, sampledStateIndexes));
            }
            // Weight sample according to likelihood
            double weight = 1.0;
            for (Potential potential : potentialsOfEvidence) {
                // Ignore potentials that belong to parentless nodes as they are constant across samples
                if (potential.getVariables().size() > 1 || potential.getProbability(sampledStateIndexes) == 0) {
                    weight *= potential.getProbability(sampledStateIndexes);
                }
            }
            for (Potential potential : linkRestrictions) {
                weight *= potential.getProbability(sampledStateIndexes);
            }

            jointProbability.values[getSampleIndex(variables, offsets, sampledStateIndexes)] += weight;

            accumulatedWeight += weight;
            if (weight > 0)
                positiveSampleCount++;

        }
        try {
            // Normalize
            DiscretePotentialOperations.normalize(jointProbability);
        } catch (NormalizeNullVectorException e) {
            throw new IncompatibleEvidenceException(e.getMessage());
        }
        return jointProbability;
    }


}
