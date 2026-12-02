import unittest
from check_api import differences


class CompatibilityTest(unittest.TestCase):
    def test_removal_descriptor_and_default_to_abstract_changes_fail(self):
        old={'a.Api':{'declaration':'public interface a.Api {','members':{'work()V':'public default void work();'}}}
        self.assertTrue(differences(old,{}))
        self.assertTrue(differences(old,{'a.Api':{'declaration':old['a.Api']['declaration'],'members':{}}}))
        self.assertTrue(differences(old,{'a.Api':{'declaration':old['a.Api']['declaration'],'members':{'work()V':'public abstract void work();'}}}))

    def test_additive_default_methods_pass_but_new_abstract_obligations_fail(self):
        old={'a.Api':{'declaration':'public interface a.Api {','members':{}}}
        current={'a.Api':{'declaration':old['a.Api']['declaration'],'members':{'work()V':'public default void work();'}}}
        self.assertEqual([],differences(old,current))
        current['a.Api']['members']['work()V']='public abstract void work();'
        self.assertIn('Added abstract obligation',differences(old,current)[0])
