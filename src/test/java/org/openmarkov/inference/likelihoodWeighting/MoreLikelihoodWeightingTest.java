/*
 * Copyright (c) CISIAD, UNED, Spain,  2018. Licensed under the GPLv3 licence
 * Unless required by applicable law or agreed to in writing,
 * this code is distributed on an "AS IS" basis,
 * WITHOUT WARRANTIES OF ANY KIND.
 *//*



package org.openmarkov.inference.likelihoodWeighting;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.openmarkov.core.exception.*;
import org.openmarkov.core.inference.InferenceAlgorithm;
import org.openmarkov.core.inference.InferenceAlgorithmBNTest;
import org.openmarkov.core.model.network.EvidenceCase;
import org.openmarkov.core.model.network.Finding;
import org.openmarkov.core.model.network.NodeType;
import org.openmarkov.core.model.network.ProbNet;
import org.openmarkov.core.model.network.ProbNetOperations;
import org.openmarkov.core.model.network.Variable;
import org.openmarkov.core.model.network.potential.*;
import org.openmarkov.core.model.network.potential.canonical.TuningPotential;
import org.openmarkov.core.model.network.potential.operation.DiscretePotentialOperations;
import org.openmarkov.core.model.network.type.TuningNetworkType;
import org.openmarkov.inference.variableElimination.VariableElimination;

import java.util.*;


*/
/**
 * @author ibermejo
 *//*


public class MoreLikelihoodWeightingTest extends InferenceAlgorithmBNTest {
	private ProbNet net;
	private LikelihoodWeighting lwAlgorithm;
	private ArrayList<Variable> variables;


*/
/**
	 * @throws java.lang.Exception
	 *//*


	@Before public void setUp() throws Exception {
		net = bigNet();
		maxError = 2E-2;
	}

	@Test public void testTopologicalSorting() throws Exception {
		lwAlgorithm = new LikelihoodWeighting(net);
		lwAlgorithm.setSampleSize(100000);
		net.addLink(net.getNode("C"), net.getNode("B"), true);
		List<Variable> variablesToSort = new ArrayList<Variable>();
		variablesToSort.add(net.getVariable("B"));
		variablesToSort.add(net.getVariable("C"));
		variablesToSort.add(net.getVariable("D"));
		List<Variable> sortedVariables = ProbNetOperations.sortTopologically(net, variablesToSort);
		Assert.assertEquals(sortedVariables.get(0), net.getVariable("C"));
		Assert.assertEquals(sortedVariables.get(1), net.getVariable("B"));
		Assert.assertEquals(sortedVariables.get(2), net.getVariable("D"));
	}

	@Test public void testSampling() throws Exception {
		lwAlgorithm = new LikelihoodWeighting(net);
		List<Finding> findings = new ArrayList<Finding>();
		// Evidence: B = B1
		findings.add(new Finding(variables.get(1), 1));
		EvidenceCase evidence = new EvidenceCase(findings);
		lwAlgorithm.setPostResolutionEvidence(evidence);
		HashMap<Variable, TablePotential> lwInferenceResult = lwAlgorithm.getPosteriorValues();
		VariableElimination varEliminationAlgorithm = new VariableElimination(net);
		varEliminationAlgorithm.setPostResolutionEvidence(evidence);
		HashMap<Variable, TablePotential> veInferenceResult = varEliminationAlgorithm.getPosteriorValues();
		for (Variable variable : variables) {
			Assert.assertArrayEquals(((TablePotential) veInferenceResult.get(variable)).values,
					((TablePotential) lwInferenceResult.get(variable)).values, maxError);
		}
	}

	@Test public void testICISampling() throws Exception {
		ProbNet testNet = buildTuningTestNet();
		List<Finding> findings = new ArrayList<Finding>();
		// Evidence: X2 = decreased
		findings.add(new Finding(variables.get(1), 2));
		EvidenceCase evidence = new EvidenceCase(findings);
		lwAlgorithm = new LikelihoodWeighting(testNet);
		lwAlgorithm.setPostResolutionEvidence(evidence);
		Map<Variable, TablePotential> lwInferenceResult = lwAlgorithm.getProbsAndUtilities();
		VariableElimination varEliminationAlgorithm = new VariableElimination(testNet);
		varEliminationAlgorithm.setPostResolutionEvidence(evidence);
		Map<Variable, TablePotential> veInferenceResult = varEliminationAlgorithm.getProbsAndUtilities();
		for (Variable variable : variables) {
			Assert.assertArrayEquals(((TablePotential) veInferenceResult.get(variable)).values,
					((TablePotential) lwInferenceResult.get(variable)).values, maxError);
		}
	}

	private ProbNet bigNet() throws Exception {
		ProbNet testNet = new ProbNet();
		variables = new ArrayList<Variable>();
		variables.add(new Variable("A", 2));
		variables.add(new Variable("B", 2));
		variables.add(new Variable("C", 2));
		variables.add(new Variable("D", 2));
		variables.add(new Variable("E", 2));
		for (Variable variable : variables) {
			testNet.addNode(variable, NodeType.CHANCE);
		}
		testNet.addLink(testNet.getNode("A"), testNet.getNode("B"), true);
		testNet.addLink(testNet.getNode("A"), testNet.getNode("C"), true);
		testNet.addLink(testNet.getNode("B"), testNet.getNode("D"), true);
		testNet.addLink(testNet.getNode("B"), testNet.getNode("E"), true);
		testNet.addLink(testNet.getNode("C"), testNet.getNode("D"), true);
		// A
		UniformPotential aPotential = new UniformPotential(PotentialRole.JOINT_PROBABILITY, variables.get(0));
		testNet.addPotential(aPotential);
		// A -> B
		TablePotential abPotential = new TablePotential(PotentialRole.CONDITIONAL_PROBABILITY, variables.get(1),
				variables.get(0));
		abPotential.values = new double[] { 0.7, 0.3, 0.2, 0.8 };
		testNet.addPotential(abPotential);
		// A -> C
		TablePotential acPotential = new TablePotential(PotentialRole.CONDITIONAL_PROBABILITY, variables.get(2),
				variables.get(0));
		acPotential.values = new double[] { 0.6, 0.4, 0.25, 0.75 };
		testNet.addPotential(acPotential);
		// B -> D
		TablePotential bcdPotential = new TablePotential(PotentialRole.CONDITIONAL_PROBABILITY, variables.get(3),
				variables.get(1), variables.get(2));
		bcdPotential.values = new double[] { 0.5, 0.5, 0.5, 0.5, 0.7, 0.3, 0.2, 0.8 };
		testNet.addPotential(bcdPotential);
		// C -> E
		TablePotential cePotential = new TablePotential(PotentialRole.CONDITIONAL_PROBABILITY, variables.get(4),
				variables.get(2));
		cePotential.values = new double[] { 0.6, 0.4, 0.25, 0.75 };
		testNet.addPotential(cePotential);
		return testNet;
	}

	private ProbNet buildTuningTestNet() throws Exception {
		ProbNet testNet = new ProbNet();
		variables = new ArrayList<Variable>();
		variables.add(new Variable("X1", 3));// 0
		variables.add(new Variable("X2", 3));// 1
		variables.add(new Variable("X3", 3));// 2
		variables.add(new Variable("C", 3));// 3
		variables.add(new Variable("A1", 3));// 4
		variables.add(new Variable("Y", 3));// 5
		for (Variable variable : variables) {
			testNet.addNode(variable, NodeType.CHANCE);
		}
		testNet.addLink(testNet.getNode("C"), testNet.getNode("A1"), true);
		testNet.addLink(testNet.getNode("X1"), testNet.getNode("A1"), true);
		testNet.addLink(testNet.getNode("A1"), testNet.getNode("Y"), true);
		testNet.addLink(testNet.getNode("X2"), testNet.getNode("Y"), true);
		testNet.addLink(testNet.getNode("X3"), testNet.getNode("Y"), true);
		// X1
		TablePotential x1Potential = new TablePotential(PotentialRole.CONDITIONAL_PROBABILITY, variables.get(0));
		x1Potential.values = new double[] { 0.1, 0.7, 0.2 };
		testNet.addPotential(x1Potential);
		// X2
		TablePotential x2Potential = new TablePotential(PotentialRole.CONDITIONAL_PROBABILITY, variables.get(1));
		x2Potential.values = new double[] { 0.3, 0.6, 0.1 };
		testNet.addPotential(x2Potential);
		// X3
		TablePotential x3Potential = new TablePotential(PotentialRole.CONDITIONAL_PROBABILITY, variables.get(2));
		x3Potential.values = new double[] { 0.1, 0.8, 0.1 };
		testNet.addPotential(x3Potential);
		// C
		TablePotential cPotential = new TablePotential(PotentialRole.CONDITIONAL_PROBABILITY, variables.get(3));
		cPotential.values = new double[] { 0.3, 0.4, 0.3 };
		testNet.addPotential(cPotential);
		// C, X1 -> A1
		TablePotential cX1A1Potential = new TablePotential(PotentialRole.CONDITIONAL_PROBABILITY, variables.get(4),
				variables.get(3), variables.get(0));
		cX1A1Potential.values = new double[] { 0.9, 0.1, 0.0, 0.0, 1.0, 0.0, 0.0, 0.1, 0.9, 0.6, 0.4, 0.0, 0.0, 1.0,
				0.0, 0.0, 0.6, 0.4, 0.28, 0.68, 0.04, 0.0, 1.0, 0.0, 0.07, 0.67, 0.26 };
		testNet.addPotential(cX1A1Potential);
		// A1, X2, X3 -> Y
		TuningPotential tuningPotential = new TuningPotential(variables.get(5), variables.get(4), variables.get(1),
				variables.get(2));
		// Noisy A1
		tuningPotential
				.setNoisyParameters(variables.get(4), new double[] { 0.9, 0.1, 0.0, 0.0, 1.0, 0.0, 0.0, 0.1, 0.9 });
		// Noisy X2
		tuningPotential
				.setNoisyParameters(variables.get(1), new double[] { 0.95, 0.05, 0.0, 0.0, 1.0, 0.0, 0.0, 0.05, 0.95 });
		// Noisy X3
		tuningPotential
				.setNoisyParameters(variables.get(2), new double[] { 0.92, 0.08, 0.0, 0.0, 1.0, 0.0, 0.0, 0.08, 0.92 });
		testNet.addPotential(tuningPotential);
		return testNet;
	}


*/
/**
	 * @throws NodeNotFoundException         Tests the a priori joint probabilities obtained in the network Asia
	 * @throws UnexpectedInferenceException
	 * @throws IncompatibleEvidenceException
	 * @throws NotEvaluableNetworkException
	 *//*


	@Test public void testAPosterioriFamilyJointProbabilitiesBN_Asia()
			throws NodeNotFoundException, IncompatibleEvidenceException, UnexpectedInferenceException,
			NotEvaluableNetworkException {
				ProbNet network = bN_Asia;
				LikelihoodWeighting inferenceAlgorithm = new LikelihoodWeighting(network);
		inferenceAlgorithm.setSampleSize(100000);
		EvidenceCase evidence = new EvidenceCase();
		try {
			// T=absent, TOrC=yes
			evidence.addFinding(network, "T", "absent");
			evidence.addFinding(network, "TOrC", "yes");
		} catch (InvalidStateException | IncompatibleEvidenceException e1) {
			e1.printStackTrace();
		}

		inferenceAlgorithm.setPreResolutionEvidence(evidence);
		ArrayList<Variable> variables = new ArrayList<>();
		variables.add(network.getVariable("T"));
		variables.add(network.getVariable("TOrC"));
		variables.add(network.getVariable("L"));

		Map<Variable, TablePotential> jointProbabilities = inferenceAlgorithm.getFamilyJointProbabilities();
	}

	@Override public InferenceAlgorithm buildInferenceAlgorithm(ProbNet probNet) throws NotEvaluableNetworkException {
		LikelihoodWeighting algorithm = new LikelihoodWeighting(probNet);
		algorithm.setSampleSize(100000);
		return algorithm;
	}

	/// METHODS NOT USED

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
*/
/*
		List<int[]> parentIndexes = new ArrayList<int[]>();
		for (Potential potential : potentialsOfEvidence) {
			int[] indexes = new int[potential.getVariables().size() - 1];
			for (int j = 1; j < potential.getVariables().size(); j++) {
				indexes[j - 1] = variablesToSample.indexOf(potential.getVariable(j));
			}
			parentIndexes.add(indexes);
		}*//*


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

	public TablePotential getJointProbability(List<Variable> variables) throws IncompatibleEvidenceException {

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

*/
/*		List<int[]> parentIndexes = new ArrayList<int[]>();
		for (Potential potential : potentialsOfEvidence) {
			int[] indexes = new int[potential.getVariables().size() - 1];
			for (int j = 1; j < potential.getVariables().size(); j++) {
				indexes[j - 1] = variablesToSample.indexOf(potential.getVariable(j));
			}
			parentIndexes.add(indexes);
		}*//*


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


	public TablePotential getGlobalUtility() throws IncompatibleEvidenceException {
		return null;
	}


	*/
/**
	 * Returns the accruedWeight.
	 *
	 * @return the accruedWeight.
	 *//*

	public double getAccumulatedWeight() {
		return accumulatedWeight;
	}

	*/
/**
	 * Returns the accruedWeight.
	 *
	 * @return the accruedWeight.
	 *//*

	//Repeated
	public double getPositiveSampleRatio() {
		return positiveSampleCount / (double) sampleSize;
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


	*/
/**
	 * @return the sampleSize
	 *//*

	public int getSampleSize() {
		return sampleSize;
	}

}

*/
