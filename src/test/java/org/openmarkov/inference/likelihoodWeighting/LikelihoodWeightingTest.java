/*
 * Copyright 2011 CISIAD, UNED, Spain Licensed under the European Union Public
 * Licence, version 1.1 (EUPL) Unless required by applicable law, this code is
 * distributed on an "AS IS" basis, WITHOUT WARRANTIES OF ANY KIND.
 */

package org.openmarkov.inference.likelihoodWeighting;

import java.util.ArrayList;
import java.util.HashMap;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.openmarkov.core.model.network.EvidenceCase;
import org.openmarkov.core.model.network.Finding;
import org.openmarkov.core.model.network.NodeType;
import org.openmarkov.core.model.network.ProbNet;
import org.openmarkov.core.model.network.Variable;
import org.openmarkov.core.model.network.potential.Potential;
import org.openmarkov.core.model.network.potential.PotentialRole;
import org.openmarkov.core.model.network.potential.TablePotential;
import org.openmarkov.core.model.network.potential.UniformPotential;
import org.openmarkov.inference.variableElimination.VarEliminationBN;

/**
 * @author ibermejo
 */
public class LikelihoodWeightingTest
{
    private ProbNet             net;
    private LikelihoodWeighting lwAlgorithm;
    private ArrayList<Variable> variables;
    private double              delta = 0.1;

    /**
     * @throws java.lang.Exception
     */
    @Before
    public void setUp ()
        throws Exception
    {
        net = new ProbNet ();
        variables = new ArrayList<Variable> ();
        variables.add (new Variable ("A", 2));
        variables.add (new Variable ("B", 2));
        variables.add (new Variable ("C", 2));
        variables.add (new Variable ("D", 2));
        variables.add (new Variable ("E", 2));
        for (Variable variable : variables)
        {
            net.addVariable (variable, NodeType.CHANCE);
        }
        net.addLink (net.getProbNode ("A"), net.getProbNode ("B"), true);
        net.addLink (net.getProbNode ("A"), net.getProbNode ("C"), true);
        net.addLink (net.getProbNode ("B"), net.getProbNode ("D"), true);
        net.addLink (net.getProbNode ("B"), net.getProbNode ("E"), true);
        net.addLink (net.getProbNode ("C"), net.getProbNode ("D"), true);

        // A
        UniformPotential aPotential = new UniformPotential (PotentialRole.JOINT_PROBABILITY,
                                                            variables.get (0));
        net.addPotential (aPotential);
        
        // A -> B
        TablePotential abPotential = new TablePotential (PotentialRole.CONDITIONAL_PROBABILITY,
                                                         variables.get (1), variables.get (0));
        abPotential.values = new double[] {0.7, 0.3, 0.2, 0.8};
        net.addPotential (abPotential);
        // A -> C
        TablePotential acPotential = new TablePotential (PotentialRole.CONDITIONAL_PROBABILITY,
                                                         variables.get (2), variables.get (0));
        acPotential.values = new double[] {0.6, 0.4, 0.25, 0.75};
        net.addPotential (acPotential);
        // B -> D
        TablePotential bcdPotential = new TablePotential (PotentialRole.CONDITIONAL_PROBABILITY,
                                                         variables.get (3), variables.get (1), variables.get (2));
        bcdPotential.values = new double[] {0.5, 0.5, 0.5, 0.5, 0.7, 0.3, 0.2, 0.8};
        net.addPotential (bcdPotential);
        // C -> E
        TablePotential cePotential = new TablePotential (PotentialRole.CONDITIONAL_PROBABILITY,
                                                         variables.get (4), variables.get (2));
        cePotential.values = new double[] {0.6, 0.4, 0.25, 0.75};
        net.addPotential (cePotential);
        lwAlgorithm = new LikelihoodWeighting (net);
    }

    @Test
    public void testTopologicalSorting ()
        throws Exception
    {
        net.addLink (net.getProbNode ("C"), net.getProbNode ("B"), true);
        ArrayList<Variable> variablesToSort = new ArrayList<Variable> ();
        variablesToSort.add (net.getVariable ("B"));
        variablesToSort.add (net.getVariable ("C"));
        variablesToSort.add (net.getVariable ("D"));
        ArrayList<Variable> sortedVariables = lwAlgorithm.sortTopologically (net, variablesToSort);
        Assert.assertEquals (sortedVariables.get (0), net.getVariable ("C"));
        Assert.assertEquals (sortedVariables.get (1), net.getVariable ("B"));
        Assert.assertEquals (sortedVariables.get (2), net.getVariable ("D"));
    }

    @Test
    public void testSampling ()
        throws Exception
    {
        HashMap<Variable, Finding> findings = new HashMap<Variable, Finding> ();
        // Evidence: B = B1
        findings.put (variables.get (1), new Finding (variables.get (1), 1));
        lwAlgorithm.setEvidence (new EvidenceCase (findings));
        HashMap<Variable, Potential> lwInferenceResult = lwAlgorithm.getIndividualProbabilities ();
        
        VarEliminationBN varEliminationAlgorithm = new VarEliminationBN (net);
        varEliminationAlgorithm.setEvidence (new EvidenceCase (findings));
        HashMap<Variable, Potential> veInferenceResult = varEliminationAlgorithm.getIndividualProbabilities ();

        for(Variable variable : variables)
        {
            Assert.assertArrayEquals (((TablePotential) veInferenceResult.get (variable)).values,
                                      ((TablePotential) lwInferenceResult.get (variable)).values,
                                      delta);
        }
    }
}
