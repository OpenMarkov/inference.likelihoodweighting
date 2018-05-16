/*
 * Copyright (c) CISIAD, UNED, Spain,  2018. Licensed under the GPLv3 licence
 * Unless required by applicable law or agreed to in writing,
 * this code is distributed on an "AS IS" basis,
 * WITHOUT WARRANTIES OF ANY KIND.
 */


package org.openmarkov.inference.likelihoodWeighting;


import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.openmarkov.core.exception.*;
import org.openmarkov.core.model.network.*;
import org.openmarkov.core.model.network.potential.TablePotential;

import java.util.*;


import static org.junit.Assert.assertEquals;

// These are here in the case MoreLikelihoodWeightingTests is implemented

// import org.openmarkov.core.inference.InferenceAlgorithmBNTest;
// import org.openmarkov.inference.variableElimination.VariableElimination;

/**
 * Likelihood weighting algorithm for bayesian networks.
 /**
 * Likelihood weighting algorithm for bayesian networks.
 *
 * @author ibermejo
 * @author fjdiez
 * @author iagoparis
 * @version 1.0
 */

/**
 * Tests for LikelihoodWeighting and LogicalSamplingClass. Detailed explanations in each test header.
 */
public class StochasticPropagationTest {

	private ProbNet defaultNet; // A default net
	private double maxError; // Maximum error allowed when comparing to exact result
	private int SAMPLE_SIZE = 10000; // A default sample size

    private StochasticPropagation algorithm; // A place to put the algorithm instance that tests need
	public enum AlgorithmName {LIKELIHOOD_WEIGHTING, LOGIC_SAMPLING}; // Possible algorithms
	private AlgorithmName defaultAlgorithm; // The default algorithm. Change it in @Before.


	/**
	 * Sets a five-node net as default, a max error for stochastic deviation,
	 * and most important, the default algorithm to use. If the programmer want to check
	 * another algorithm, he or she should change it here.
	 *
	 * @throws Exception
	 */
	@Before public void setUp() throws Exception {
		defaultNet = ExampleNets.bigNet();
		maxError = 2E-2;

		// CHOOSE YOUR ALGORITHM:
		defaultAlgorithm = AlgorithmName.LIKELIHOOD_WEIGHTING;
		// defaultAlgorithm = AlgorithmName.LOGIC_SAMPLING;
	}

	/**
	 * This subroutine applies an algorithm with name {@paramref name} to a {@paramref net}.
	 * It was made to allows the switching of algorithms through an enum.
	 *
	 * @param net The net suffering the algorithm.
	 * @param name The name of the algorithm.
	 * @return The algorithm instance
	 *
	 * @throws NotEvaluableNetworkException when the algorithm is incompatible with the net.
	 */
    public StochasticPropagation returnChosenAlgorithm(ProbNet net, AlgorithmName name) throws NotEvaluableNetworkException {
	    switch (name) {
            case LIKELIHOOD_WEIGHTING:
                return new LikelihoodWeighting(net);
            case LOGIC_SAMPLING:
                return new LogicSampling(net);
            default:
                return new LikelihoodWeighting(net);

        }
    }

	/**
	 * Tests a net of one node. With the results the programmer can check if sampling is consistent.
	 * It will print the propagated potentials.
	 *
	 * @throws NotEvaluableNetworkException when the algorithm is incompatible with the net.
	 * @throws IncompatibleEvidenceException when evidence can't be propagated by the algorithm.
	 * @throws UnexpectedInferenceException
	 */
	@Test
	public void testOneNet() throws NotEvaluableNetworkException, IncompatibleEvidenceException, UnexpectedInferenceException {

		// Net creation
		ProbNet oneNet = ExampleNets.oneNet();

		// No findings
		EvidenceCase noFindings = new EvidenceCase();

		// Propagation
        algorithm = returnChosenAlgorithm(oneNet, defaultAlgorithm);
        algorithm.setPostResolutionEvidence(noFindings);
        algorithm.setSampleSize(SAMPLE_SIZE);
        HashMap<Variable,TablePotential> results = algorithm.getPosteriorValues();
        printResults(results);

	}


	/**
	 * Tests a net of two nodes.
	 * First without evidence and then with two different evidence cases.
	 * It will print the propagated potentials for each case, and the programmer must see if they are correct.
	 *
	 * @throws NotEvaluableNetworkException when the algorithm is incompatible with the net.
	 * @throws IncompatibleEvidenceException when evidence can't be propagated by the algorithm.
	 * @throws UnexpectedInferenceException
	 * @throws NodeNotFoundException
	 * @throws InvalidStateException when the state from the evidence is wrong.
	 */
	@Test
	public void testTwoNet() throws NotEvaluableNetworkException, IncompatibleEvidenceException,
			UnexpectedInferenceException, NodeNotFoundException, InvalidStateException {

		// Net creation
		ProbNet twoNet = ExampleNets.twoNet();


		// EVIDENCE CASES
		List<Variable> variables = twoNet.getVariables();
		ArrayList<EvidenceCase> findingCases = new ArrayList<>();

		// No findings
		EvidenceCase noFindings = new EvidenceCase();
		findingCases.add(noFindings);

		// One finding
			// Evidence: B = B1
		EvidenceCase oneFinding = new EvidenceCase();
		oneFinding.addFinding(new Finding(variables.get(1), 1));
		findingCases.add(oneFinding);

			// Evidence: A = A1
		EvidenceCase oneOtherFinding = new EvidenceCase();
		oneOtherFinding.addFinding(new Finding(variables.get(0), 1));
		findingCases.add(oneOtherFinding);

        // Propagation
        for (EvidenceCase findings : findingCases) {
            algorithm = returnChosenAlgorithm(twoNet, AlgorithmName.LOGIC_SAMPLING);
            algorithm.setPostResolutionEvidence(findings);
            algorithm.setSampleSize(SAMPLE_SIZE);
            HashMap<Variable, TablePotential> results = algorithm.getPosteriorValues();
			printResults(results);
		}

	}


	/**
	 * Tests a net of five nodes. Check its structure in the links section of ExampleNets.bigNet().
	 * First without evidence and then with three different evidence cases, varying the number of finfings.
	 * It will print the propagated potentials for each case and the programmer must see if they are correct.
	 *
	 * @throws NotEvaluableNetworkException when the algorithm is incompatible with the net.
	 * @throws IncompatibleEvidenceException when evidence can't be propagated by the algorithm.
	 * @throws NodeNotFoundException
	 * @throws InvalidStateException when the state from the evidence is wrong.
	 */
	@Test
	public void testBigNet() throws NotEvaluableNetworkException, IncompatibleEvidenceException,
			NodeNotFoundException, InvalidStateException {

		// Net creation
		ProbNet bigNet = ExampleNets.bigNet();


		// EVIDENCE CASES
		List<Variable> variables = bigNet.getVariables();
		ArrayList<EvidenceCase> findingCases = new ArrayList<>();

		// No findings
		EvidenceCase noFindings = new EvidenceCase();
		findingCases.add(noFindings);

		// One finding: A = A1
		EvidenceCase oneFinding = new EvidenceCase();
		oneFinding.addFinding(new Finding(variables.get(0), 1));
		findingCases.add(oneFinding);

		// Two findings: D = D1, E = E0
		EvidenceCase twoFindings = new EvidenceCase();
		twoFindings.addFinding(new Finding(variables.get(3), 1));
		twoFindings.addFinding(new Finding(variables.get(4), 0));
		findingCases.add(twoFindings);

		// Three findings: A = A1, C = C0, E = E0
		EvidenceCase threeFindings = new EvidenceCase();
		threeFindings.addFinding(new Finding(variables.get(0), 1));
		threeFindings.addFinding(new Finding(variables.get(2), 0));
		threeFindings.addFinding(new Finding(variables.get(4), 0));
		findingCases.add(threeFindings);

		// Propagation
        for (EvidenceCase findings : findingCases) {
            algorithm = returnChosenAlgorithm(bigNet, defaultAlgorithm);
            algorithm.setPostResolutionEvidence(findings);
            algorithm.setSampleSize(1000000);
            HashMap<Variable, TablePotential> results = algorithm.getPosteriorValues();
            printResults(results);
        }

	}


	/**
	 * Tests the Asia net, a net about diseases that you may have brought from Asia.
	 * Check its structure in the links section of ExampleNets.asiaNet().
	 *
	 * There are a test without evidence and then with one evidence case.
	 * This time the programmer doesn't have to check anything. The assertions check the results for you.
	 *
	 * Anyways, it will print the propagated potentials for each case.
	 *
	 * @throws NotEvaluableNetworkException when the algorithm is incompatible with the net.
	 * @throws IncompatibleEvidenceException when evidence can't be propagated by the algorithm.
	 * @throws UnexpectedInferenceException
	 * @throws NodeNotFoundException
	 * @throws InvalidStateException when the state from the evidence is wrong.
	 */
	@Test
	public void testAsiaNet() throws NotEvaluableNetworkException, IncompatibleEvidenceException,
			UnexpectedInferenceException, NodeNotFoundException, InvalidStateException {

		// Net creation
		ProbNet asiaNet = ExampleNets.buildBN_asia_java();

        // No findings
        EvidenceCase noFindings = new EvidenceCase();

        // Because of the assertions, each algorithm run must be explicitly before
        algorithm = returnChosenAlgorithm(asiaNet, defaultAlgorithm);
        algorithm.setPostResolutionEvidence(noFindings);
        algorithm.setSampleSize(SAMPLE_SIZE);
        HashMap<Variable,TablePotential> results = algorithm.getPosteriorValues();
        printResults(results);

		// Check probabilities

        // AsiaNet variables for reference
        List<Variable> variables = asiaNet.getVariables();

		Variable A = asiaNet.getVariable("VisitToAsia");
		TablePotential tpA = results.get(A);
		assertEquals(tpA.values[0], 0.9900, maxError);
		assertEquals(tpA.values[1], 0.0100, maxError);

		Variable S = asiaNet.getVariable("Smoker");
		TablePotential tpS = results.get(S);
		assertEquals(tpS.values[0], 0.5, maxError);
		assertEquals(tpS.values[1], 0.5, maxError);

		Variable T = asiaNet.getVariable("Tuberculosis");
		TablePotential tpT = results.get(T);
		assertEquals(tpT.values[0], 0.9896, maxError);
		assertEquals(tpT.values[1], 0.0104, maxError);

		Variable L = asiaNet.getVariable("LungCancer");
		TablePotential tpL = results.get(L);
		assertEquals(tpL.values[0], 0.945, maxError);
		assertEquals(tpL.values[1], 0.055, maxError);

		Variable B = asiaNet.getVariable("Bronchitis");
		TablePotential tpB = results.get(B);
		assertEquals(tpB.values[0], 0.55, maxError);
		assertEquals(tpB.values[1], 0.45, maxError);

		Variable E = asiaNet.getVariable("TuberculosisOrCancer");
		TablePotential tpE = results.get(E);
		assertEquals(tpE.values[0], 0.935172, maxError);
		assertEquals(tpE.values[1], 0.064828, maxError);

		Variable X = asiaNet.getVariable("X-ray");
		TablePotential tpX = results.get(X);
		assertEquals(tpX.values[0], 0.8897096, maxError);
		assertEquals(tpX.values[1], 0.1102904, maxError);

		Variable D = asiaNet.getVariable("Dyspnea");
		TablePotential tpD = results.get(D);
		assertEquals(tpD.values[0], 0.5640294, maxError);
		assertEquals(tpD.values[1], 0.4359706, maxError);



		// One finding: X_Ray = yes
		EvidenceCase oneFinding = new EvidenceCase();
		oneFinding.addFinding(new Finding(X,  X.getStateIndex("yes")));

        algorithm = returnChosenAlgorithm(asiaNet, defaultAlgorithm);
        algorithm.setPreResolutionEvidence(oneFinding);
        algorithm.setSampleSize(SAMPLE_SIZE);
        results = algorithm.getPosteriorValues();
        printResults(results);

        // Check probabilities

		// Variable A: "VisitToAsia"
		tpA = results.get(A);
		assertEquals(tpA.values[0], 0.9868, maxError);
		assertEquals(tpA.values[1], 0.0132, maxError);

		// Variable S: "Smoker"
		tpS = results.get(S);
		assertEquals(tpS.values[0], 0.3122, maxError);
		assertEquals(tpS.values[1], 0.6878, maxError);

		// Variable T: "Tuberculosis"
		tpT = results.get(T);
		assertEquals(tpT.values[0], 0.9076, maxError);
		assertEquals(tpT.values[1], 0.0924, maxError);

		// Variable L: "LungCancer"
		tpL = results.get(L);
		assertEquals(tpL.values[0], 0.5113, maxError);
		assertEquals(tpL.values[1], 0.4887, maxError);

		// Variable B: "Bronchitis"
		tpB = results.get(B);
		assertEquals(tpB.values[0], 0.4937, maxError);
		assertEquals(tpB.values[1], 0.5063, maxError);

		// Variable E: "TuberculosisOrCancer"
		tpE = results.get(E);
		assertEquals(tpE.values[0], 0.4240, maxError);
		assertEquals(tpE.values[1], 0.5760, maxError);

		// Variable D: "Dyspnea"
		tpD = results.get(D);
		assertEquals(tpD.values[0], 0.3592, maxError);
		assertEquals(tpD.values[1], 0.6408, maxError);



	}

	private void printResults(HashMap<Variable,TablePotential> results) {

		// Nested class to compare variable's names and order them
		class VariableNameOrder implements Comparator<Variable> {
			public int compare(Variable v1, Variable v2) {
				String s1 = v1.toString().toLowerCase(); // Convert to lower case.
				String s2 = v2.toString().toLowerCase();
				return s1.compareTo(s2); // Compare lower-case Strings.
			}
		}

		// Ordering
		TreeMap<Variable, TablePotential> orderedLwInferenceResult =
				new TreeMap<Variable, TablePotential>(new VariableNameOrder());
		orderedLwInferenceResult.putAll(results);

		// Printing
		for (Map.Entry<Variable, TablePotential> node : orderedLwInferenceResult.entrySet()) {

			String key = node.getKey().toString();
			String value = node.getValue().toString();
			System.out.println(key + " " + value);

			// If likelihoodWeighting or LogicSampling, print more data

			System.out.println(algorithm.getPositiveSampleCount());
			System.out.println(algorithm.getPositiveSampleRatio());

		}
		System.out.println();
	}

	/**
	 * Auxiliary method that prints nicely a matrix of doubles to standard output.
	 *
	 * @param matrix A double[][] array.
	 */
	public static void matrixPrettyPrint(double[][] matrix) {
		int rows, columns; // size of the matrix in column and rows
		rows = matrix.length;
		columns = matrix[0].length;

		System.out.println();
		for (int row = 0; row < rows; row++) {
			System.out.print("  |");
			for (int column = 0; column < columns; column++) {
				// print each element formated to create pretty columns
				if (column == 0) {
					System.out.printf("%4.2f", matrix[row][column]);
				} else {
					System.out.printf("%5.2f", matrix[row][column]);
				}
			}
			System.out.println("  |"); // pretty matrix bounds
		}
		System.out.println();
	} // end matrixPrettyPrint

	/**
	 * Tests if topological sorting is working.
	 *
	 * @throws Exception
	 */
	@Test
	public void testTopologicalSorting() throws Exception {
		algorithm = returnChosenAlgorithm(defaultNet, defaultAlgorithm);
		algorithm.setSampleSize(100000);
		defaultNet.addLink(defaultNet.getNode("C"), defaultNet.getNode("B"), true);
		List<Variable> variablesToSort = new ArrayList<Variable>();
		variablesToSort.add(defaultNet.getVariable("B"));
		variablesToSort.add(defaultNet.getVariable("C"));
		variablesToSort.add(defaultNet.getVariable("D"));
		List<Variable> sortedVariables = ProbNetOperations.sortTopologically(defaultNet, variablesToSort);
		Assert.assertEquals(sortedVariables.get(0), defaultNet.getVariable("C"));
		Assert.assertEquals(sortedVariables.get(1), defaultNet.getVariable("B"));
		Assert.assertEquals(sortedVariables.get(2), defaultNet.getVariable("D"));
	}




}
