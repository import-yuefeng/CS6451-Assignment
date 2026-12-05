"""Unit tests for the Mazlami tool, on small hand-made change histories (no git needed).

Run from migration/mazlami:  python3 -m unittest discover tests
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from clustering import clusters, spanning_tree  # noqa: E402
from coupling import combine, contributor, logical, words  # noqa: E402
from metrics import average_domain_redundancy, cohesion_and_coupling, team_size_reduction  # noqa: E402


def event(author, *classes):
    return ("sha", author, "2026-10-01", frozenset(classes))


class LogicalCouplingTest(unittest.TestCase):
    def test_counts_classes_changed_in_the_same_commit(self):
        events = [event("J", "Fleet", "Vehicle"), event("J", "Fleet", "Vehicle"), event("T", "Fleet", "Booking")]
        self.assertEqual({("Fleet", "Vehicle"): 2, ("Booking", "Fleet"): 1}, logical(events))

    def test_skips_big_commits(self):
        big = event("J", *[f"C{i}" for i in range(20)])
        self.assertEqual({}, logical([big], max_files=15))


class ContributorCouplingTest(unittest.TestCase):
    def test_jaccard_of_shared_authors(self):
        events = [event("J", "Payment", "Customer"), event("T", "Payment")]
        # Payment {J, T}, Customer {J}: 1 shared of 2
        self.assertEqual({("Customer", "Payment"): 0.5}, contributor(events))

    def test_no_shared_author_means_no_edge(self):
        self.assertEqual({}, contributor([event("J", "Payment"), event("T", "Fleet")]))


class SemanticWordsTest(unittest.TestCase):
    def test_splits_camel_case_and_drops_java_keywords(self):
        self.assertEqual(["payment", "gateway", "hold"], words("public class PaymentGateway { void hold() }"))

    def test_keeps_acronyms_together(self):
        self.assertIn("vin", words("String VIN;"))


class CombineTest(unittest.TestCase):
    def test_each_strategy_is_scaled_to_one_first(self):
        total = combine((1, {("A", "B"): 10, ("B", "C"): 5}), (1, {("A", "B"): 0.5}))
        self.assertAlmostEqual(2.0, total[("A", "B")])
        self.assertAlmostEqual(0.5, total[("B", "C")])


class ClusteringTest(unittest.TestCase):
    # two tight groups joined by one weak edge
    nodes = ["A1", "A2", "A3", "B1", "B2", "B3"]
    weights = {("A1", "A2"): 5, ("A2", "A3"): 4, ("A1", "A3"): 3,
               ("B1", "B2"): 5, ("B2", "B3"): 4, ("A3", "B1"): 1}

    def test_maximum_spanning_tree_keeps_the_strongest_edges(self):
        tree = spanning_tree(self.nodes, self.weights)
        self.assertEqual(len(self.nodes) - 1, len(tree))
        self.assertNotIn((3, "A1", "A3"), tree)

    def test_cutting_the_weakest_edge_splits_the_two_groups(self):
        self.assertEqual([["A1", "A2", "A3"], ["B1", "B2", "B3"]], clusters(self.nodes, self.weights, k=2))

    def test_one_part_when_k_is_one(self):
        self.assertEqual([self.nodes], clusters(self.nodes, self.weights, k=1))


class MetricsTest(unittest.TestCase):
    def test_team_size_reduction(self):
        authors = {"A": {"J"}, "B": {"J"}, "C": {"T", "S"}}
        # service 1 has 1 dev, service 2 has 2 devs; 3 devs overall -> (1 + 2) / 2 / 3
        self.assertEqual(0.5, team_size_reduction([["A", "B"], ["C"]], authors))

    def test_domain_redundancy_is_zero_for_separate_vocabularies(self):
        sources = {"Pay": "PaymentGateway hold release", "Car": "VehicleFleet mileage service"}
        self.assertEqual(0.0, average_domain_redundancy([["Pay"], ["Car"]], sources))

    def test_cohesion_and_cross_service_coupling(self):
        weights = {("A", "B"): 3, ("B", "C"): 1}
        cohesion, across = cohesion_and_coupling([["A", "B"], ["C"]], weights)
        self.assertEqual([0.75, 0.0], cohesion)
        self.assertEqual(1, across)


if __name__ == "__main__":
    unittest.main()
